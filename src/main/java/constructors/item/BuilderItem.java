package constructors.item;

import java.awt.geom.Line2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

import constructors.ConstructorsMod;
import constructors.drawables.ConstructorTileDrawable;
import constructors.drawables.ConstructorTileDrawable.TileDrawableOptions;
import constructors.drawables.ConstructorTileDrawable.TileHighlightType;
import necesse.engine.localization.Localization;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.engine.network.packet.PacketOpenContainer;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.ContainerRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.registries.ObjectRegistry;
import necesse.engine.util.GameBlackboard;
import necesse.entity.DamagedObjectEntity;
import necesse.entity.mobs.PlayerMob;
import necesse.entity.mobs.itemAttacker.ItemAttackSlot;
import necesse.entity.mobs.itemAttacker.ItemAttackerMob;
import necesse.entity.objectEntity.ObjectEntity;
import necesse.entity.pickup.ItemPickupEntity;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;
import necesse.inventory.PlayerInventorySlot;
import necesse.inventory.container.item.ItemInventoryContainer;
import necesse.inventory.item.Item;
import necesse.inventory.item.placeableItem.objectItem.ObjectItem;
import necesse.inventory.item.toolItem.ToolType;
import necesse.inventory.recipe.Ingredient;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.ObjectPlaceOption;
import necesse.level.maps.Level;
import necesse.level.maps.LevelTile;
import necesse.level.maps.TilePosition;
import necesse.level.maps.multiTile.MultiTile;

public class BuilderItem extends ConstructorItem {

	public BuilderItem() {
		super();
	}
	
	@Override
	public ListGameTooltips getPreEnchantmentTooltips(InventoryItem item, PlayerMob perspective,
			GameBlackboard blackboard) {
		ListGameTooltips tooltips = new ListGameTooltips();			
		tooltips.add(Localization.translate("builder", "buildertip1"));
		tooltips.add(Localization.translate("builder", "buildertip2"));
		tooltips.add(Localization.translate("builder", "buildertip3"));
		tooltips.add(Localization.translate("builder", "buildertip4"));
		tooltips.add(Localization.translate("builder", "buildertip5"));
		tooltips.add(Localization.translate("builder", "buildertip6"));
		tooltips.add(Localization.translate("builder", "buildertip7"));
		tooltips.add(super.getPreEnchantmentTooltips(item, perspective, blackboard));
		return tooltips;
	}
			
	private ObjectItem getSafeObjectItem(GameObject obj) {
		if (obj == null || obj.getID() == 0) return null;
		try {
			MultiTile multiTile = obj.getMultiTile(0);
			if (!multiTile.isMaster) {
				GameObject masterObject = multiTile.getMasterObject();
				if (masterObject != null && masterObject != obj) {
					return getSafeObjectItem(masterObject);
				}
			}
			Item item = ItemRegistry.getItem(obj.getStringID());
			if (item instanceof ObjectItem) {
				return (ObjectItem) item;
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	private void destroyObjectCleanly(Level level, int tileX, int tileY) {
		GameObject obj = level.getObject(0, tileX, tileY);
		if (obj == null || obj.getID() == 0) return;

		byte rotation = level.getObjectRotation(0, tileX, tileY);
		MultiTile multiTile = obj.getMultiTile(rotation);

		for (MultiTile.CoordinateValue<Integer> coord : multiTile.getIDs(tileX, tileY)) {
			if (level.getObjectID(0, coord.tileX, coord.tileY) == coord.value) {
				GameObject partObj = level.getObject(0, coord.tileX, coord.tileY);
				ObjectEntity objectEntity = level.entityManager.getObjectEntity(coord.tileX, coord.tileY);
				if (objectEntity != null) {
					if (level.isServer()) {
						ArrayList<ItemPickupEntity> droppedPickups = new ArrayList<>();
						objectEntity.onObjectDestroyed(partObj, null, droppedPickups);
					}
					objectEntity.remove();
				}

				DamagedObjectEntity damagedEntity = level.entityManager.getDamagedObjectEntity(coord.tileX, coord.tileY);
				if (damagedEntity != null) {
					damagedEntity.updateObjectDamage(0, 0, true);
				}

				level.setObject(coord.tileX, coord.tileY, 0);
				level.objectLayer.setIsPlayerPlaced(0, coord.tileX, coord.tileY, false);
				if (level.isServer()) {
					level.sendObjectChangePacket(level.getServer(), coord.tileX, coord.tileY, 0, 0);
				}
			}
		}
	}

	@Override
	public InventoryItem onAttack(Level level, int x, int y, ItemAttackerMob attackerMob, int attackHeight,
			InventoryItem me, ItemAttackSlot slot, int animAttack, int seed, GNDItemMap mapContent) {

		if (level == null || level.isProtected || !(attackerMob instanceof PlayerMob)) return me;
		PlayerMob p = (PlayerMob) attackerMob;

		InventoryItem objectInvItem = getBucketInvItem(me);
		ObjectItem objectInBucket = (objectInvItem != null && objectInvItem.item instanceof ObjectItem)
				? (ObjectItem) objectInvItem.item
				: null;
		int numTilesInBucket = objectInvItem != null ? objectInvItem.getAmount() : 0;
		if (objectInBucket == null || numTilesInBucket <= 0) return me;

		Map<ObjectItem, Integer> replacedCounts = new LinkedHashMap<>();
		LevelTile[][] targetTiles = this.getTargetTiles(me, p, new TilePosition(level, x / 32, y / 32));
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearOutOfRangeTiles(targetTiles, p, this.getMaxPlacementRange(me));

			GameObject placedObject = objectInBucket.getObject();
			int airID = ObjectRegistry.getObjectID("air");
			int objectsExpended = 0;

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					if (objectsExpended >= numTilesInBucket) break;
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null) {
						continue;
					}

					GameObject existingObj = level.getObject(targetTile.tileX, targetTile.tileY);
					if (existingObj != null && existingObj.toolType == ToolType.UNBREAKABLE) {
						continue;
					}
					ObjectItem highlightedObjectItem = getSafeObjectItem(existingObj);
					if (highlightedObjectItem != null && highlightedObjectItem.getID() == objectInBucket.getID()) {
						continue;
					}

					ObjectPlaceOption po = objectInBucket.getBestPlaceOption(level,
							targetTile.tileX * 32,
							targetTile.tileY * 32,
							objectInvItem,
							p, (Line2D) null, true);

					if (po != null) {
						GameObject objAtPlace = level.getObject(po.tileX, po.tileY);
						if (objAtPlace != null && objAtPlace.toolType == ToolType.UNBREAKABLE) {
							continue;
						}

						String checkResult = placedObject.canPlace(level, po.tileX, po.tileY, po.rotation, true);
						boolean canPlace = placedObject.isMultiTile()
								? (checkResult == null)
								: (!"liquid".equals(checkResult) && !"shore".equals(checkResult) && !"outsidelevel".equals(checkResult));

						if (canPlace && level.isServer()) {
							ObjectItem itemAtPlace = getSafeObjectItem(objAtPlace);
							if (objAtPlace != null && objAtPlace.getID() != 0 && objAtPlace.getID() != airID) {
								if (itemAtPlace != null && !objAtPlace.isGrass) {
									replacedCounts.merge(itemAtPlace, 1, Integer::sum);
								}
								destroyObjectCleanly(level, po.tileX, po.tileY);
							}
							objectsExpended += 1;
							placedObject.placeObject(level, po.tileX, po.tileY, po.rotation, true);
							for (MultiTile.CoordinateValue<Integer> coord : placedObject.getMultiTile(po.rotation).getIDs(po.tileX, po.tileY)) {
								level.sendObjectUpdatePacket(coord.tileX, coord.tileY);
							}
						}
					}
				}
			}

			if (level.isServer()) {
				if (objectsExpended > 0) {
					this.removeFromBucket(me, objectsExpended);
					if (slot != null) {
						slot.markDirty();
					}
				}
				for (Map.Entry<ObjectItem, Integer> entry : replacedCounts.entrySet()) {
					InventoryItem stack = new InventoryItem(entry.getKey(), entry.getValue());
					p.getInv().addItemsDropRemaining(stack, "give", p, false, true);
				}
			}
		}

		return me;
	}

	@Override
	public InventoryItem onLevelInteract(Level level, int x, int y, ItemAttackerMob attackerMob, int attackHeight,
			InventoryItem me, ItemAttackSlot slot, int seed, GNDItemMap mapContent) {

		if (level == null || level.isProtected || !(attackerMob instanceof PlayerMob)) return me;
		PlayerMob p = (PlayerMob) attackerMob;

		LevelTile[][] targetTiles = this.getTargetTiles(me, p, new TilePosition(level, x / 32, y / 32));
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearOutOfRangeTiles(targetTiles, p, this.getMaxPlacementRange(me));
			ObjectItem targetObjectType = getCurrentObject(me);
			boolean startedEmpty = (targetObjectType == null);
			int airID = ObjectRegistry.getObjectID("air");
			int addCurrentObjects = 0;

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null) {
						continue;
					}
					GameObject gameObjOnTile = level.getObject(targetTile.tileX, targetTile.tileY);
					if (gameObjOnTile == null || gameObjOnTile.getID() == 0 || gameObjOnTile.toolType == ToolType.UNBREAKABLE) {
						continue;
					}
					ObjectItem objectOnTile = getSafeObjectItem(gameObjOnTile);
					if (objectOnTile == null || objectOnTile.getID() == airID) {
						continue;
					}

					if (targetObjectType == null) {
						targetObjectType = objectOnTile;
					}
					if (objectOnTile.getID() == targetObjectType.getID()) {
						if (level.isServer()) {
							addCurrentObjects += 1;
							destroyObjectCleanly(level, targetTile.tileX, targetTile.tileY);
						}
					}
				}
			}
			if (level.isServer() && addCurrentObjects > 0 && targetObjectType != null) {
				int remainder = startedEmpty
						? setBucketItem(me, new InventoryItem(targetObjectType, addCurrentObjects))
						: addBucketAmount(me, addCurrentObjects);
				if (remainder > 0) {
					InventoryItem overflow = new InventoryItem(targetObjectType, remainder);
					p.getInv().addItemsDropRemaining(overflow, "give", p, false, true);
				}
				if (slot != null) {
					slot.markDirty();
				}
			}
		}
		return me;
	}

	@Override
	public void onMouseHoverTile(InventoryItem me, GameCamera camera, PlayerMob perspective, int mouseX, int mouseY,
			TilePosition pos, boolean isDebug) {

		if (perspective != null && perspective.getLevel() != null && pos != null) {
			LevelTile[][] targetTiles = this.getTargetTiles(me, perspective, pos);

			final InventoryItem objectInvItem = getBucketInvItem(me);
			final ObjectItem objectInBucket = (objectInvItem != null && objectInvItem.item instanceof ObjectItem)
					? (ObjectItem) objectInvItem.item
					: null;
			int objID = objectInBucket != null ? objectInBucket.getObject().getID() : -1;

			ConstructorTileDrawable<GameObject> highlightDraw = new ConstructorTileDrawable<GameObject>(
					perspective.getLevel(),
					perspective,
					camera,
					targetTiles,
					objID,
					this.getMaxPlacementRange(me),
					(lvObj) -> lvObj.level.getObject(lvObj.tileX, lvObj.tileY),
					(lvObj, tgtObj) -> lvObj.getID() != tgtObj
			);

			highlightDraw.perTileDrawStep = new TileDrawableOptions() {
				@Override
				public void draw(Level level, PlayerMob perspective, LevelTile tile, TileHighlightType highlightType) {
					if (tile == null || objectInBucket == null) return;
					if (highlightType == TileHighlightType.OUT_OF_RANGE || highlightType == TileHighlightType.ALREADY_PAINTED_TILE) return;

					ObjectPlaceOption po = objectInBucket.getBestPlaceOption(level,
							tile.tileX * 32,
							tile.tileY * 32,
							objectInvItem,
							perspective, (Line2D) null, true);

					if (po != null) {
						GameObject placedObject = objectInBucket.getObject();
						String checkResult = placedObject.canPlace(level, po.tileX, po.tileY, po.rotation, true);
						boolean canPlace = placedObject.isMultiTile()
								? (checkResult == null)
								: (!"liquid".equals(checkResult) && !"shore".equals(checkResult) && !"outsidelevel".equals(checkResult));

						if (canPlace) {
							float alpha = 0.5F;
							po.object.drawMultiTilePreview(level, po.tileX, po.tileY, po.rotation, alpha, perspective, camera);
						}
					}
				}
			};
			highlightDraw.draw(perspective.getLevel().tickManager());
		}
	}

	@Override
	protected void openContainer(ServerClient client, PlayerInventorySlot inventorySlot) {
		PacketOpenContainer p = new PacketOpenContainer(ConstructorsMod.BUILDER_CONTAINER,
				ItemInventoryContainer.getContainerContent(this, inventorySlot));
		ContainerRegistry.openAndSendContainer(client, p);
	}

	@Override
	public boolean isValidRequestItem(Item item) {
		return item instanceof ObjectItem;
	}

	public ObjectItem getCurrentObject(InventoryItem me) {
		InventoryItem item = getBucketInvItem(me);
		if (item != null && item.item instanceof ObjectItem) {
			return (ObjectItem) item.item;
		}
		return null;
	}

	@Override
	protected Ingredient[] getSpecialUpgradeCost(int nextTier) {
		switch (nextTier) {
		case 1: return new Ingredient[]{
				new Ingredient(ObjectRegistry.getObject("woodwall").getObjectItem().getStringID(), 100)
		};
		case 2: return new Ingredient[]{
				new Ingredient(ObjectRegistry.getObject("sandstonerock").getObjectItem().getStringID(), 100),
				new Ingredient(ObjectRegistry.getObject("rock").getObjectItem().getStringID(), 100),
				new Ingredient(ObjectRegistry.getObject("snowrock").getObjectItem().getStringID(), 100),
		};
		case 3: return new Ingredient[]{
				new Ingredient(ObjectRegistry.getObject("deepsandstonerock").getObjectItem().getStringID(), 100),
				new Ingredient(ObjectRegistry.getObject("deepsnowrock").getObjectItem().getStringID(), 100),
				new Ingredient(ObjectRegistry.getObject("deeprock").getObjectItem().getStringID(), 100),
		};
		case 4: return new Ingredient[]{
				new Ingredient(ObjectRegistry.getObject("dungeonwall").getObjectItem().getStringID(), 100)
		};
		case 5: return new Ingredient[]{
				new Ingredient("upgradeshard", 50)
		};
		default: return new Ingredient[]{new Ingredient("upgradeshard", nextTier * 20)};
		}	
	}	
}
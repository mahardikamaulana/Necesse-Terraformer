package constructors.item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

import constructors.ConstructorsMod;
import constructors.drawables.ConstructorTileDrawable;
import necesse.engine.localization.Localization;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.engine.network.packet.PacketChangeObject;
import necesse.engine.network.packet.PacketOpenContainer;
import necesse.engine.network.packet.PacketPlaceObject;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.ContainerRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.registries.ObjectLayerRegistry;
import necesse.engine.registries.ObjectRegistry;
import necesse.engine.util.GameBlackboard;
import necesse.engine.util.GameMath;
import necesse.engine.util.GameUtils;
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
import necesse.level.gameObject.WallTorchObject;
import necesse.level.maps.Level;
import necesse.level.maps.LevelObject;
import necesse.level.maps.LevelTile;
import necesse.level.maps.TilePosition;
import necesse.level.maps.levelData.settlementData.settler.personalities.ClumsySettlerPersonality;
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

	/** Where an object goes, and whether the object already on that layer has to be removed first. */
	private record Placement(ObjectPlaceOption option, int layerID, boolean replaces) {
	}

	/**
	 * Finds where the object can be placed for a tile. Prefers a free object layer, so carpets go under furniture and
	 * decorations go on tables, and only then replaces an existing object.
	 */
	private Placement findPlacement(Level level, ObjectItem objectItem, InventoryItem invItem, PlayerMob player,
			int tileX, int tileY) {
		GameObject baseObject = level.getObject(tileX, tileY);
		if (baseObject.toolType == ToolType.UNBREAKABLE) return null;
		ObjectItem baseItem = getSafeObjectItem(baseObject);
		if (baseItem != null && baseItem.getID() == objectItem.getID()) return null;

		int dir = player.isAttacking ? player.beforeAttackDir : player.getDir();
		boolean isWallTorch = objectItem.getObject() instanceof WallTorchObject;
		Placement replacement = null;
		for (ObjectPlaceOption po : objectItem.getPlaceOptions(level, tileX * 32, tileY * 32, player, dir, true)) {
			// The wall version of a torch is a different object, which the tool could not scoop back up
			if (po.object instanceof WallTorchObject && !isWallTorch) continue;
			if (isProtected(level, po.object, po.rotation, po.tileX, po.tileY)) continue;

			for (int layerID : po.object.getValidObjectLayers()) {
				GameObject existing = level.getObject(layerID, po.tileX, po.tileY);
				if (existing.toolType == ToolType.UNBREAKABLE) continue;

				String error = po.object.canPlace(level, layerID, po.tileX, po.tileY, po.rotation, true, false);
				if (error == null) return new Placement(po, layerID, false);

				if (replacement == null && !po.object.isMultiTile()
						&& !"liquid".equals(error) && !"shore".equals(error) && !"outsidelevel".equals(error)
						&& objectItem.canReplace(po.object, level, layerID, po.tileX, po.tileY, po.rotation, player, null, true, invItem, error)
						&& !isProtected(level, existing, level.getObjectRotation(layerID, po.tileX, po.tileY), po.tileX, po.tileY)) {
					replacement = new Placement(po, layerID, true);
				}
			}
		}
		return replacement;
	}

	/** Returns the layer holding an object of the given type, or of any type if it is null. Returns -1 if there is none. */
	private int findScoopLayer(Level level, int tileX, int tileY, ObjectItem type) {
		for (int layerID = 0; layerID < ObjectLayerRegistry.getTotalLayers(); layerID++) {
			GameObject obj = level.getObject(layerID, tileX, tileY);
			if (obj.getID() == 0 || obj.toolType == ToolType.UNBREAKABLE) continue;
			ObjectItem item = getSafeObjectItem(obj);
			if (item == null || (type != null && item.getID() != type.getID())) continue;
			if (isProtected(level, obj, level.getObjectRotation(layerID, tileX, tileY), tileX, tileY)) continue;
			return layerID;
		}
		return -1;
	}

	private boolean canScoop(LevelTile tile) {
		return findScoopLayer(tile.level, tile.tileX, tile.tileY, null) != -1;
	}

	private boolean isProtected(Level level, GameObject obj, int rotation, int tileX, int tileY) {
		for (MultiTile.CoordinateValue<Integer> coord : obj.getMultiTile(rotation).getIDs(tileX, tileY)) {
			if (level.isProtected(coord.tileX, coord.tileY)) return true;
		}
		return false;
	}

	/** Removes a whole object on the server. Anything stored inside it drops on the ground. */
	private void destroyObjectCleanly(Level level, int layerID, int tileX, int tileY) {
		GameObject obj = level.getObject(layerID, tileX, tileY);
		if (obj.getID() == 0) return;

		byte rotation = level.getObjectRotation(layerID, tileX, tileY);
		for (MultiTile.CoordinateValue<Integer> coord : obj.getMultiTile(rotation).getIDs(tileX, tileY)) {
			if (level.getObjectID(layerID, coord.tileX, coord.tileY) == coord.value) {
				GameObject partObj = level.getObject(layerID, coord.tileX, coord.tileY);
				ObjectEntity objectEntity = layerID == 0 ? level.entityManager.getObjectEntity(coord.tileX, coord.tileY) : null;
				if (objectEntity != null) {
					ArrayList<ItemPickupEntity> droppedPickups = new ArrayList<>();
					for (InventoryItem stored : partObj.getEntityDroppedItems(level, layerID, coord.tileX, coord.tileY, "onDestroyed")) {
						ItemPickupEntity pickup = stored.getPickupEntity(level, coord.tileX * 32 + 16, coord.tileY * 32 + 16);
						level.entityManager.pickups.add(pickup);
						droppedPickups.add(pickup);
					}
					objectEntity.onObjectDestroyed(partObj, null, droppedPickups);
					objectEntity.remove();
				}

				DamagedObjectEntity damagedEntity = level.entityManager.getDamagedObjectEntity(coord.tileX, coord.tileY);
				if (damagedEntity != null) {
					damagedEntity.updateObjectDamage(layerID, 0, true);
				}

				level.objectLayer.setObject(layerID, coord.tileX, coord.tileY, 0);
				level.objectLayer.setObjectRotation(layerID, coord.tileX, coord.tileY, 0);
				level.objectLayer.setIsPlayerPlaced(layerID, coord.tileX, coord.tileY, false);
				sendObjectLayer(level, layerID, coord.tileX, coord.tileY);
			}
		}
	}

	/**
	 * After the base object on a tile was removed or replaced: moves what was under or on top of it down to the base
	 * layer if that is free, like the game does, and drops what can no longer stay.
	 */
	private void settleOtherLayers(Level level, int tileX, int tileY) {
		for (int layerID = 1; layerID < ObjectLayerRegistry.getTotalLayers(); layerID++) {
			GameObject obj = level.getObject(layerID, tileX, tileY);
			if (obj.getID() == 0) continue;

			byte rotation = level.getObjectRotation(layerID, tileX, tileY);
			boolean isPlayerPlaced = level.objectLayer.isPlayerPlaced(layerID, tileX, tileY);
			if (obj.isMultiTileMaster() && level.getObjectID(0, tileX, tileY) == 0 && obj.getValidObjectLayers().contains(0)
					&& obj.canPlace(level, 0, tileX, tileY, rotation, isPlayerPlaced, true) == null) {
				obj.moveMasterToLayer(level, layerID, 0, tileX, tileY);
				for (MultiTile.CoordinateValue<Integer> coord : obj.getMultiTile(rotation).getIDs(tileX, tileY)) {
					sendObjectLayer(level, layerID, coord.tileX, coord.tileY);
					sendObjectLayer(level, 0, coord.tileX, coord.tileY);
				}
			} else {
				obj.checkIsValid(level, layerID, tileX, tileY);
			}
		}
	}

	private void sendObjectLayer(Level level, int layerID, int tileX, int tileY) {
		// Level.sendObjectUpdatePacket always sends the base layer's object, whatever layer it is given
		level.getServer().network.sendToClientsWithTile(new PacketChangeObject(level, layerID, tileX, tileY), level, tileX, tileY);
	}

	/** Finds the object that a right-click at this position would open, use or repair. */
	private LevelObject getInteractObject(Level level, int x, int y, PlayerMob player) {
		return GameUtils.getInteractObjectHit(level, x, y, 0,
				lo -> lo.isInInteractRange(player) && (ClumsySettlerPersonality.isRepairableFurniture(lo) || lo.canInteract(player)),
				null);
	}

	private boolean isStoredObject(InventoryItem me, GameObject object) {
		ObjectItem stored = getCurrentObject(me);
		ObjectItem item = getSafeObjectItem(object);
		return stored != null && item != null && stored.getID() == item.getID();
	}

	// Lets the tool scoop chests and doors like the stored one. canLevelInteract leaves all others to the game.
	@Override
	public boolean overridesObjectInteract(Level level, PlayerMob player, InventoryItem item) {
		return true;
	}

	@Override
	public boolean canLevelInteract(Level level, int x, int y, ItemAttackerMob attackerMob, InventoryItem item) {
		if (!(attackerMob instanceof PlayerMob)) return true;
		LevelObject hit = getInteractObject(level, x, y, (PlayerMob) attackerMob);
		return hit == null || isStoredObject(item, hit.object);
	}

	@Override
	protected boolean scoopsInsteadOfInteract(Level level, int x, int y, PlayerMob player, InventoryItem item) {
		LevelObject hit = getInteractObject(level, x, y, player);
		return hit != null && isStoredObject(item, hit.object);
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
		LevelTile[][] targetTiles = this.getTargetTiles(me, p, new TilePosition(level, GameMath.getTileCoordinate(x), GameMath.getTileCoordinate(y)));
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearBlockedTiles(targetTiles, p, this.getMaxPlacementRange(me));

			int objectsExpended = 0;

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					if (objectsExpended >= numTilesInBucket) break;
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null || !level.isServer()) {
						continue;
					}

					Placement placement = findPlacement(level, objectInBucket, objectInvItem, p, targetTile.tileX, targetTile.tileY);
					if (placement == null) continue;

					ObjectPlaceOption po = placement.option();
					int layerID = placement.layerID();
					ArrayList<MultiTile.CoordinateValue<Integer>> replacedParts = null;
					if (placement.replaces()) {
						GameObject replaced = level.getObject(layerID, po.tileX, po.tileY);
						ObjectItem replacedItem = getSafeObjectItem(replaced);
						if (replacedItem != null && !replaced.isGrass) {
							replacedCounts.merge(replacedItem, 1, Integer::sum);
						}
						if (layerID == 0) {
							replacedParts = replaced.getMultiTile(level.getObjectRotation(0, po.tileX, po.tileY)).getIDs(po.tileX, po.tileY);
						}
						destroyObjectCleanly(level, layerID, po.tileX, po.tileY);
					}

					// Can still fail after a replace, for example if the old object was hiding a liquid
					if (po.object.canPlace(level, layerID, po.tileX, po.tileY, po.rotation, true, false) == null) {
						objectsExpended += 1;
						po.object.placeObject(level, layerID, po.tileX, po.tileY, po.rotation, true);
						level.getServer().network.sendToClientsWithTile(
								new PacketPlaceObject(level, null, layerID, po.tileX, po.tileY, po.object.getID(), po.rotation, true, false),
								level, po.tileX, po.tileY);
					}
					if (replacedParts != null) {
						for (MultiTile.CoordinateValue<Integer> coord : replacedParts) {
							settleOtherLayers(level, coord.tileX, coord.tileY);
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

		TilePosition center = new TilePosition(level, GameMath.getTileCoordinate(x), GameMath.getTileCoordinate(y));
		LevelTile[][] targetTiles = this.getTargetTiles(me, p, center);
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearBlockedTiles(targetTiles, p, this.getMaxPlacementRange(me));
			ObjectItem targetObjectType = getCurrentObject(me);
			boolean startedEmpty = (targetObjectType == null);
			if (startedEmpty) {
				LevelTile sampleTile = findSampleTile(targetTiles, center, this::canScoop);
				if (sampleTile == null) return me;
				int sampleLayer = findScoopLayer(level, sampleTile.tileX, sampleTile.tileY, null);
				targetObjectType = getSafeObjectItem(level.getObject(sampleLayer, sampleTile.tileX, sampleTile.tileY));
			}
			int addCurrentObjects = 0;

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null) {
						continue;
					}
					int layerID = findScoopLayer(level, targetTile.tileX, targetTile.tileY, targetObjectType);
					if (layerID == -1) {
						continue;
					}

					GameObject scooped = level.getObject(layerID, targetTile.tileX, targetTile.tileY);
					if (level.isServer()) {
						addCurrentObjects += 1;
						byte rotation = level.getObjectRotation(layerID, targetTile.tileX, targetTile.tileY);
						destroyObjectCleanly(level, layerID, targetTile.tileX, targetTile.tileY);
						if (layerID == 0) {
							for (MultiTile.CoordinateValue<Integer> coord : scooped.getMultiTile(rotation).getIDs(targetTile.tileX, targetTile.tileY)) {
								settleOtherLayers(level, coord.tileX, coord.tileY);
							}
						}
					}
				}
			}
			if (level.isServer() && addCurrentObjects > 0) {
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
	protected void drawGuide(InventoryItem me, GameCamera camera, PlayerMob perspective, TilePosition pos) {

		if (perspective != null && perspective.getLevel() != null && pos != null) {
			Level level = perspective.getLevel();
			LevelTile[][] targetTiles = this.getTargetTiles(me, perspective, pos);
			int range = this.getMaxPlacementRange(me);
			Predicate<LevelTile> isBlocked = (tile) -> isBlocked(tile, perspective, range);

			LevelTile sampleTile = null;
			Map<LevelTile, Placement> placements = new LinkedHashMap<>();
			if (getCurrentObject(me) == null) {
				sampleTile = findSampleTile(targetTiles, pos, (tile) -> !isBlocked.test(tile) && canScoop(tile));
			} else {
				placements = findPlacements(level, me, perspective, targetTiles, isBlocked);
			}

			new ConstructorTileDrawable(
					camera,
					targetTiles,
					sampleTile != null ? sampleTile.tileX : pos.tileX,
					sampleTile != null ? sampleTile.tileY : pos.tileY,
					isBlocked,
					placements::containsKey
			).draw(level.tickManager());

			for (Placement placement : placements.values()) {
				ObjectPlaceOption po = placement.option();
				po.object.drawMultiTilePreview(level, po.tileX, po.tileY, po.rotation, 0.5F, perspective, camera);
			}
		}
	}

	/** The tiles where the stored object can be placed right now. */
	private Map<LevelTile, Placement> findPlacements(Level level, InventoryItem me, PlayerMob player,
			LevelTile[][] targetTiles, Predicate<LevelTile> isBlocked) {
		InventoryItem invItem = getBucketInvItem(me);
		ObjectItem objectItem = (ObjectItem) invItem.item;
		Map<LevelTile, Placement> placements = new LinkedHashMap<>();
		for (LevelTile[] row : targetTiles) {
			for (LevelTile tile : row) {
				if (tile == null || isBlocked.test(tile)) continue;
				Placement placement = findPlacement(level, objectItem, invItem, player, tile.tileX, tile.tileY);
				if (placement != null) placements.put(tile, placement);
			}
		}
		return placements;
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
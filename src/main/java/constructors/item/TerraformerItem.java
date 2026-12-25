package constructors.item;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import constructors.ConstructorsMod;
import constructors.drawables.ConstructorTileDrawable;
import necesse.engine.localization.Localization;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.engine.network.packet.PacketOpenContainer;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.ContainerRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.registries.ObjectLayerRegistry;
import necesse.engine.registries.TileRegistry;
import necesse.engine.util.GameBlackboard;
import necesse.engine.util.GameMath;
import necesse.entity.mobs.PlayerMob;
import necesse.entity.mobs.itemAttacker.ItemAttackSlot;
import necesse.entity.mobs.itemAttacker.ItemAttackerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;
import necesse.inventory.PlayerInventorySlot;
import necesse.inventory.container.item.ItemInventoryContainer;
import necesse.inventory.item.Item;
import necesse.inventory.item.placeableItem.tileItem.TileItem;
import necesse.inventory.recipe.Ingredient;
import necesse.level.gameObject.GameObject;
import necesse.level.gameTile.GameTile;
import necesse.level.maps.Level;
import necesse.level.maps.LevelTile;
import necesse.level.maps.TilePosition;

public class TerraformerItem extends ConstructorItem {

	public TerraformerItem() {
		super();
	}
	
	@Override
	public ListGameTooltips getPreEnchantmentTooltips(InventoryItem item, PlayerMob perspective,
			GameBlackboard blackboard) {			
		ListGameTooltips tooltips = new ListGameTooltips();		
		tooltips.add(Localization.translate("terraformer", "terraformertip1"));
		tooltips.add(Localization.translate("terraformer", "terraformertip2"));
		tooltips.add(Localization.translate("terraformer", "terraformertip3"));
		tooltips.add(Localization.translate("terraformer", "terraformertip4"));
		tooltips.add(Localization.translate("terraformer", "terraformertip5"));
		tooltips.add(Localization.translate("terraformer", "terraformertip6"));
		tooltips.add(Localization.translate("terraformer", "terraformertip7"));
		tooltips.add(super.getPreEnchantmentTooltips(item, perspective, blackboard));
		return tooltips;
	}
			
	private TileItem getSafeTileItem(GameTile tile) {
		if (tile == null || tile.getID() == 0) return null;
		try {
			Item item = ItemRegistry.getItem(tile.getStringID());
			if (item instanceof TileItem) {
				return (TileItem) item;
			}
		} catch (Exception ignored) {
		}
		return null;
	}

	private boolean canScoop(LevelTile tile) {
		return tile.tile.getID() != TileRegistry.dirtID && getSafeTileItem(tile.tile) != null;
	}

	/**
	 * Like the game does after changing a tile, removes what can no longer stay on or next to the changed tiles, for
	 * example walls that are now standing in water.
	 */
	private void checkChangedTiles(Level level, List<LevelTile> changedTiles) {
		Set<TileKey> neighbors = new HashSet<>();
		Set<TileKey> affected = new HashSet<>();
		for (LevelTile tile : changedTiles) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					TileKey key = new TileKey(tile.tileX + dx, tile.tileY + dy);
					if (level.isProtected(key.x(), key.y())) continue;
					affected.add(key);
					if (dx != 0 || dy != 0) neighbors.add(key);
				}
			}
		}
		for (TileKey key : neighbors) {
			level.getTile(key.x(), key.y()).checkIsValid(level, key.x(), key.y());
		}
		for (TileKey key : affected) {
			for (int layerID = 0; layerID < ObjectLayerRegistry.getTotalLayers(); layerID++) {
				GameObject object = level.getObject(layerID, key.x(), key.y());
				if (object.getID() != 0) {
					object.checkIsValid(level, layerID, key.x(), key.y());
				}
			}
		}
	}

	private record TileKey(int x, int y) {
	}

	@Override
	public InventoryItem onAttack(Level level, int x, int y, ItemAttackerMob attackerMob, int attackHeight,
			InventoryItem me, ItemAttackSlot slot, int animAttack, int seed, GNDItemMap mapContent) {

		if (level == null || level.isProtected || !(attackerMob instanceof PlayerMob)) return me;
		PlayerMob p = (PlayerMob) attackerMob;

		InventoryItem tileInvItem = getBucketInvItem(me);
		TileItem tileInBucket = (tileInvItem != null && tileInvItem.item instanceof TileItem)
				? (TileItem) tileInvItem.item
				: null;
		int numTilesInBucket = tileInvItem != null ? tileInvItem.getAmount() : 0;
		if (tileInBucket == null || numTilesInBucket <= 0) return me;

		Map<TileItem, Integer> replacedCounts = new LinkedHashMap<>();
		LevelTile[][] targetTiles = this.getTargetTiles(me, p, new TilePosition(level, GameMath.getTileCoordinate(x), GameMath.getTileCoordinate(y)));
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearBlockedTiles(targetTiles, p, this.getMaxPlacementRange(me));
			int tilesExpended = 0;
			List<LevelTile> changedTiles = new ArrayList<>();

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					if (tilesExpended >= numTilesInBucket) break;
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null || targetTile.tile == null) {
						continue;
					}

					TileItem highlightedTileItem = getSafeTileItem(targetTile.tile);
					if (highlightedTileItem == null || highlightedTileItem.getID() != tileInBucket.getID()) {
						if (level.isServer()) {
							if (highlightedTileItem != null && targetTile.tile.getID() != TileRegistry.dirtID) {
								replacedCounts.merge(highlightedTileItem, 1, Integer::sum);
							}
							tilesExpended += 1;
							changedTiles.add(targetTile);
							level.sendTileChangePacket(level.getServer(), targetTile.tileX, targetTile.tileY, tileInBucket.tileID);
							level.tileLayer.setIsPlayerPlaced(targetTile.tileX, targetTile.tileY, true);
						}
					}
				}
			}

			if (level.isServer()) {
				if (tilesExpended > 0) {
					this.removeFromBucket(me, tilesExpended);
					if (slot != null) {
						slot.markDirty();
					}
				}
				checkChangedTiles(level, changedTiles);
				for (Map.Entry<TileItem, Integer> entry : replacedCounts.entrySet()) {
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
			TileItem targetTileType = getCurrentTile(me);
			boolean startedEmpty = (targetTileType == null);
			if (startedEmpty) {
				LevelTile sampleTile = findSampleTile(targetTiles, center, this::canScoop);
				if (sampleTile == null) return me;
				targetTileType = getSafeTileItem(sampleTile.tile);
			}
			int addTiles = 0;
			List<LevelTile> changedTiles = new ArrayList<>();

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null || !canScoop(targetTile)) {
						continue;
					}
					if (targetTile.tile.getID() == targetTileType.tileID) {
						if (level.isServer()) {
							changedTiles.add(targetTile);
							addTiles += 1;
							level.sendTileChangePacket(level.getServer(), targetTile.tileX, targetTile.tileY, targetTile.tile.getDestroyedTile());
							level.tileLayer.setIsPlayerPlaced(targetTile.tileX, targetTile.tileY, true);
						}
					}
				}
			}
			if (level.isServer()) {
				if (addTiles > 0) {
					int remainder = startedEmpty
							? setBucketItem(me, new InventoryItem(targetTileType, addTiles))
							: addBucketAmount(me, addTiles);
					if (remainder > 0) {
						InventoryItem overflow = new InventoryItem(targetTileType, remainder);
						p.getInv().addItemsDropRemaining(overflow, "give", p, false, true);
					}
					if (slot != null) {
						slot.markDirty();
					}
				}
				checkChangedTiles(level, changedTiles);
			}
		}
		return me;
	}

	@Override
	protected void drawGuide(InventoryItem me, GameCamera camera, PlayerMob perspective, TilePosition pos) {

		if (perspective != null && perspective.getLevel() != null && pos != null) {
			LevelTile[][] targetTiles = this.getTargetTiles(me, perspective, pos);
			TileItem tileInBucket = getCurrentTile(me);
			int range = this.getMaxPlacementRange(me);
			Predicate<LevelTile> isBlocked = (tile) -> isBlocked(tile, perspective, range);
			LevelTile sampleTile = tileInBucket == null
					? findSampleTile(targetTiles, pos, (tile) -> !isBlocked.test(tile) && canScoop(tile))
					: null;

			new ConstructorTileDrawable(
					camera,
					targetTiles,
					sampleTile != null ? sampleTile.tileX : pos.tileX,
					sampleTile != null ? sampleTile.tileY : pos.tileY,
					isBlocked,
					(tile) -> tileInBucket != null && tile.tile.getID() != tileInBucket.tileID
			).draw(perspective.getLevel().tickManager());
		}
	}

	@Override
	protected void openContainer(ServerClient client, PlayerInventorySlot inventorySlot) {
		PacketOpenContainer p = new PacketOpenContainer(ConstructorsMod.TERRAFORMER_CONTAINER,
				ItemInventoryContainer.getContainerContent(this, inventorySlot));
		ContainerRegistry.openAndSendContainer(client, p);
	}

	@Override
	public boolean isValidRequestItem(Item item) {
		return item instanceof TileItem;
	}

	public TileItem getCurrentTile(InventoryItem me) {
		InventoryItem item = getBucketInvItem(me);
		if (item != null && item.item instanceof TileItem) {
			return (TileItem) item.item;
		}
		return null;
	}

	@Override
	protected Ingredient[] getSpecialUpgradeCost(int nextTier) {
		switch (nextTier) {
			case 1: return new Ingredient[]{
					new Ingredient(TileRegistry.getTile(TileRegistry.grassID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.sandID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.snowID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.swampGrassID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.plainsGrassID).getTileItem().getStringID(), 100)
			};
			case 2: return new Ingredient[]{
					new Ingredient(TileRegistry.getTile(TileRegistry.rockID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.sandstoneID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.swampRockID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.graniteRockID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.snowRockID).getTileItem().getStringID(), 100)
			};
			case 3: return new Ingredient[]{
					new Ingredient(TileRegistry.getTile(TileRegistry.deepRockID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.deepSandstoneID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.deepSwampRockID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.deepStoneFloorID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.deepSnowRockID).getTileItem().getStringID(), 100)
			};
			case 4: return new Ingredient[]{
					new Ingredient(TileRegistry.getTile(TileRegistry.dungeonFloorID).getTileItem().getStringID(), 100),
					new Ingredient(TileRegistry.getTile(TileRegistry.lavaID).getTileItem().getStringID(), 50)
			};
			case 5: return new Ingredient[]{
					new Ingredient("upgradeshard", 50)
			};
			default: return new Ingredient[]{new Ingredient("upgradeshard", nextTier * 20)};
		}		
	}	
}

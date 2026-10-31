package constructors.item;

import java.util.LinkedHashMap;
import java.util.Map;

import constructors.ConstructorsMod;
import constructors.drawables.ConstructorTileDrawable;
import necesse.engine.localization.Localization;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.engine.network.packet.PacketOpenContainer;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.ContainerRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.registries.TileRegistry;
import necesse.engine.util.GameBlackboard;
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
		LevelTile[][] targetTiles = this.getTargetTiles(me, p, new TilePosition(level, x / 32, y / 32));
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearOutOfRangeTiles(targetTiles, p, this.getMaxPlacementRange(me));
			int tilesExpended = 0;
			boolean modifiedLiquidOrShore = false;
			boolean bucketTileIsLiquid = TileRegistry.getTile(tileInBucket.tileID).isLiquid;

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

							if (targetTile.tile.isLiquid || bucketTileIsLiquid || level.isShore(targetTile.tileX, targetTile.tileY)) {
								modifiedLiquidOrShore = true;
							}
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
				if (modifiedLiquidOrShore && level.liquidManager != null) {
					level.liquidManager.calculateShores();
				}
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

		LevelTile[][] targetTiles = this.getTargetTiles(me, p, new TilePosition(level, x / 32, y / 32));
		if (targetTiles != null && targetTiles.length > 0) {
			this.clearOutOfRangeTiles(targetTiles, p, this.getMaxPlacementRange(me));
			TileItem targetTileType = getCurrentTile(me);
			boolean startedEmpty = (targetTileType == null);
			int addTiles = 0;
			boolean modifiedLiquidOrShore = false;

			for (int i = 0; i < targetTiles.length; i++) {
				for (int j = 0; j < targetTiles[i].length; j++) {
					LevelTile targetTile = targetTiles[i][j];
					if (targetTile == null || targetTile.tile == null) {
						continue;
					}
					if (targetTile.tile.getID() == TileRegistry.dirtID) {
						continue;
					}
					TileItem tileOnTile = getSafeTileItem(targetTile.tile);
					if (tileOnTile == null) {
						continue;
					}

					if (targetTileType == null) {
						targetTileType = tileOnTile;
					}
					if (targetTile.tile.getID() == targetTileType.tileID) {
						if (level.isServer()) {
							if (targetTile.tile.isLiquid || level.isShore(targetTile.tileX, targetTile.tileY)) {
								modifiedLiquidOrShore = true;
							}
							addTiles += 1;
							level.sendTileChangePacket(level.getServer(), targetTile.tileX, targetTile.tileY, targetTile.tile.getDestroyedTile());
							level.tileLayer.setIsPlayerPlaced(targetTile.tileX, targetTile.tileY, true);
						}
					}
				}
			}
			if (level.isServer()) {
				if (addTiles > 0 && targetTileType != null) {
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
				if (modifiedLiquidOrShore && level.liquidManager != null) {
					level.liquidManager.calculateShores();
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
			TileItem tileInBucket = getCurrentTile(me);
			int tileID = tileInBucket != null ? tileInBucket.tileID : -1;

			ConstructorTileDrawable<GameTile> highlightDraw = new ConstructorTileDrawable<GameTile>(
					perspective.getLevel(),
					perspective,
					camera,
					targetTiles,
					tileID,
					this.getMaxPlacementRange(me),
					(lvTile) -> lvTile.tile,
					(lvTile, tgTileID) -> lvTile.getID() == tgTileID
			);

			highlightDraw.draw(perspective.getLevel().tickManager());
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

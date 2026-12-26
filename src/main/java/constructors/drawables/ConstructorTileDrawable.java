package constructors.drawables;

import java.awt.Color;
import java.util.function.Predicate;

import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawOptions.texture.SharedTextureDrawOptions;
import necesse.gfx.drawables.SortedDrawable;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.maps.LevelTile;

/**
 * Draws the guide squares: red where the tool can't be used, green where it will place something, yellow on the tile it
 * takes its type from, and white elsewhere.
 */
public class ConstructorTileDrawable extends SortedDrawable {

	public static GameTexture highlightTexture;

	private final GameCamera camera;
	private final LevelTile[][] targetTiles;
	private final int sampleTileX;
	private final int sampleTileY;
	private final Predicate<LevelTile> isBlocked;
	private final Predicate<LevelTile> willPlace;

	public ConstructorTileDrawable(GameCamera camera, LevelTile[][] targetTiles, int sampleTileX, int sampleTileY,
			Predicate<LevelTile> isBlocked, Predicate<LevelTile> willPlace) {
		this.camera = camera;
		this.targetTiles = targetTiles;
		this.sampleTileX = sampleTileX;
		this.sampleTileY = sampleTileY;
		this.isBlocked = isBlocked;
		this.willPlace = willPlace;
	}

	@Override
	public void draw(TickManager tickManager) {
		if (highlightTexture == null) return;

		// Not lit by the level, so the guide stays readable at night and in caves
		// GameTexture.initSharedDraw() only exists in the new-renderer beta, this constructor is in both builds
		SharedTextureDrawOptions squares = new SharedTextureDrawOptions(highlightTexture);
		for (LevelTile[] row : this.targetTiles) {
			for (LevelTile tile : row) {
				if (tile == null) continue;
				squares.addFull()
						.size(32, 32)
						.color(this.getColor(tile))
						.alpha(0.8F)
						.pos(this.camera.getTileDrawX(tile.tileX), this.camera.getTileDrawY(tile.tileY));
			}
		}
		squares.draw();
	}

	private Color getColor(LevelTile tile) {
		if (this.isBlocked.test(tile)) return Color.RED;
		if (this.willPlace.test(tile)) return Color.GREEN;
		if (tile.tileX == this.sampleTileX && tile.tileY == this.sampleTileY) return Color.YELLOW;
		return Color.WHITE;
	}

	@Override
	public int getPriority() {
		return Integer.MAX_VALUE;
	}
}

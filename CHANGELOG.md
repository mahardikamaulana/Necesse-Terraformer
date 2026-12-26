# Changelog

All notable changes to the **Terraformer Fix** mod will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.3] - 2026-12-26

### Fixed
- **Size Hotkeys Respond Every Time**: The hotkeys that change the shape size (`.` and `,` by default) now react to every press. Most quick taps used to be ignored. The size shown above the player no longer overlaps when you tap quickly.
- **Settings Window**: The list of shapes now always has the same order. The size number has its own space between the buttons.

## [1.1.2] - 2026-12-26

### Fixed
- **Crash on the Normal Game Version**: Holding the Terraformer or Builder no longer crashes the game on the default (stable) Steam branch. 1.1.1 only worked on the "new renderer" beta. This version works on both.

## [1.1.1] - 2026-12-25

### Changed
- **Necesse 1.4.1**: The mod now targets Necesse **1.4.1**.
- **Clearer Guide**: Green squares now show where something will be placed for both tools. The Terraformer used to mark the tiles it would skip. The guide also stays bright at night and in caves.
- **Chests and Doors**: Right-clicking a chest or door of the type stored in the Builder now scoops it instead of opening it. All others still open.

### Fixed
- **Placement Matches the Guide**: The Terraformer and Builder now place and scoop exactly on the highlighted squares everywhere in the world. In the northern half of the map (negative Y) they were hitting one tile too low, and in the western half (negative X) one tile too far right.
- **Chest Contents Are Kept**: Scooping or replacing a chest, station or other object that stores items now drops its contents on the ground instead of deleting them.
- **Furniture Is No Longer Destroyed by Decorations**: The Builder now places carpets under furniture, and torches and decorations on top of tables, instead of replacing the furniture. It can scoop them back up from there too.
- **Protected Areas**: Both tools now respect protection on single tiles, such as boss arenas and some dungeon rooms, and show those tiles in red.
- **Controller Aiming**: With a controller, the guide, placing and scooping now all use the same spot.
- **Empty Tools Pick the Right Material**: An empty tool now takes the tile or object closest to the center, marked in yellow, instead of the top-left one.
- **Circle and Ring Sizes**: Sizes 1 and 2 now work, and even sizes are no longer one tile too wide.
- **Water and Lava Under Objects**: Objects that can't stand in or next to a liquid now drop as items when the Terraformer places it under them.

## [1.1.0] - 2026-10-31

### Added
- **Necesse 1.3.3 Compatibility**: Updated game version targeting and verified compatibility for Necesse **1.3.3**.
- **Protected Area Support**: Tools now respect settlement and zone protections, preventing unintentional modifications in protected regions.
- **Instant Multiplayer Sync**: Shape and size adjustments now synchronize immediately between host and players when updated via the settings menu or hotkeys.

### Changed
- **Centered Shape Preview**: Shape highlight previews now center directly on your cursor instead of anchoring from the top-left corner.
- **Accurate Line Placement**: Line shape orientation now consistently matches the direction your character is facing and swinging.
- **Clean Multi-Tile Object Removal**: Scooping or replacing multi-tile objects (doors, beds, crafting tables, etc.) now safely removes the whole structure without leaving behind invisible or ghost blocks.
- **Neater Inventory Returns**: Scooped tiles and objects are automatically bundled into full item stacks in your inventory before dropping any overflow.

### Fixed
- **Unbreakable Objects**: The Builder tool no longer attempts to destroy or replace indestructible world objects.
- **Hotkey Resizing Stability**: Fixed a multiplayer crash/disconnect that could occur when resizing tools in specific inventory slots.
- **Shore & Liquid Rendering**: Fixed shorelines and liquid borders not updating smoothly after scooping or placing water and lava.

## [1.0.0] - 2026-10-30

### Added
- **Necesse 1.3.2 Compatibility**: Updated and ported the mod to support Necesse version 1.3.2 and Java 17.
- **Tool Upgrades (Tiers 1–5)**: Upgrade both the Terraformer and Builder at the Upgrade Station to gain increased placement range and larger maximum shape sizes.
- **Multiplayer Hotkey Resizing**: Full multiplayer support for adjusting shape sizes on the fly with `,` (size down) and `.` (size up).
- **Cross-Platform Support**: Added automatic install path detection for both macOS and Windows Steam installations.


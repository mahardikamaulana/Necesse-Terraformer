# Changelog

All notable changes to the **Terraformer Fix** mod will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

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


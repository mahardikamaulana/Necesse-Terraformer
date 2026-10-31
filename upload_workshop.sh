#!/bin/bash
set -e

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$DIR"

# 1. Locate steamcmd
STEAMCMD=""
if command -v steamcmd >/dev/null 2>&1; then
    STEAMCMD="steamcmd"
elif [ -f "$HOME/Steam/steamcmd.sh" ]; then
    STEAMCMD="$HOME/Steam/steamcmd.sh"
elif [ -f "/opt/homebrew/bin/steamcmd" ]; then
    STEAMCMD="/opt/homebrew/bin/steamcmd"
elif [ -f "/usr/local/bin/steamcmd" ]; then
    STEAMCMD="/usr/local/bin/steamcmd"
elif [ -f "$HOME/Library/Application Support/Steam/steamcmd/steamcmd.sh" ]; then
    STEAMCMD="$HOME/Library/Application Support/Steam/steamcmd/steamcmd.sh"
fi

if [ -z "$STEAMCMD" ]; then
    echo "❌ Error: steamcmd could not be found. Please ensure SteamCMD is installed."
    exit 1
fi

echo "==> Using SteamCMD at: $STEAMCMD"

# 2. Build mod jar
echo "==> Building mod jar..."
./gradlew buildModJar

# 3. Stage files in build/workshop
WORKSHOP_DIR="$DIR/build/workshop"
rm -rf "$WORKSHOP_DIR"
mkdir -p "$WORKSHOP_DIR"

JAR_FILE=$(ls -t "$DIR/build/jar/"*.jar 2>/dev/null | head -n 1)
if [ -z "$JAR_FILE" ] || [ ! -f "$JAR_FILE" ]; then
    echo "❌ Error: Built mod jar not found in build/jar/"
    exit 1
fi

cp "$JAR_FILE" "$WORKSHOP_DIR/"
if [ -f "$DIR/preview.png" ]; then
    cp "$DIR/preview.png" "$WORKSHOP_DIR/"
fi

echo "==> Workshop staging folder prepared at: $WORKSHOP_DIR"
ls -lh "$WORKSHOP_DIR"

# 4. Verify VDF
VDF_FILE="$DIR/workshop_item.vdf"
if [ ! -f "$VDF_FILE" ]; then
    echo "❌ Error: $VDF_FILE not found."
    exit 1
fi

# 5. Determine Steam username
STEAM_USERNAME="${1:-unknown1134}"

echo ""
echo "==> Uploading Terraformer Fix to Steam Workshop (Item ID: 3788787022, App ID: 1169040)..."
echo "==> Logging in as: $STEAM_USERNAME"
echo ""

"$STEAMCMD" +login "$STEAM_USERNAME" +workshop_build_item "$VDF_FILE" +quit

echo ""
echo "✅ Workshop upload process finished: https://steamcommunity.com/sharedfiles/filedetails/?id=3788787022"

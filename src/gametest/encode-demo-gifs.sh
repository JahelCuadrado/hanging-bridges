#!/bin/sh
# Dev only: turns each frame folder written by DemoGifsClientGameTest into a looping GIF.
# Usage: encode-demo-gifs.sh <frames dir> <output dir>. Needs ffmpeg on PATH.
set -eu

FRAMES_DIR="$1"
OUTPUT_DIR="$2"
FPS=15

mkdir -p "$OUTPUT_DIR"
for dir in "$FRAMES_DIR"/*/; do
	name=$(basename "$dir")
	ls "$dir"0000.png > /dev/null 2>&1 || continue
	# The world view changes every pixel each frame: keep the GIFs small enough for Modrinth.
	ffmpeg -loglevel error -y -framerate "$FPS" -i "$dir%04d.png" \
		-vf "fps=10,scale=600:-1:flags=lanczos,split[a][b];[a]palettegen=stats_mode=diff:max_colors=96[p];[b][p]paletteuse=dither=none:diff_mode=rectangle" \
		-loop 0 "$OUTPUT_DIR/$name.gif"
	echo "$OUTPUT_DIR/$name.gif"
done

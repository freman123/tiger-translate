#!/usr/bin/env bash
# Prepare the llama.cpp fork with the int2 / KleidiAI SME2 kernel needed by
# Hy-MT1.5-1.8B-Q2_0c.gguf (GGML_TYPE_Q2_0C = 40). PR #19357 is still unmerged.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DIR="${LLAMA_DIR:-$ROOT/third_party/llama.cpp}"
URL="${LLAMA_GIT_URL:-https://github.com/ggml-org/llama.cpp}"
SHA="2af64dd00a6689a7bfaf69b4768a944d0ec6bade"
if [ ! -d "$DIR/.git" ]; then
  mkdir -p "$(dirname "$DIR")"
  git clone "$URL" "$DIR"
fi
cd "$DIR"
git fetch origin pull/19357/head:q2c || true
git checkout -q "$SHA"
echo "llama.cpp ready for 2-bit: $(git log --oneline | head -1)"

#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
dest="$(mktemp -d)"
trap 'rm -rf "$dest"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d "$dest" app/src/main/java/cn/shiti/glass/{Biff,Tables,Question,Import}.java tests/*.java
java -ea -cp "$dest" cn.shiti.glass.Rules
if [ "$#" -gt 0 ]; then java -ea -cp "$dest" cn.shiti.glass.Check "$@"; fi

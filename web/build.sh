#!/bin/sh
# Builds the browser demo into dist/. Needs a JDK (17 or newer) and Maven.
set -e
cd "$(dirname "$0")/.."

mvn -B -q clean package
rm -rf dist
mkdir dist
cp web/index.html web/style.css web/demo.js target/neoshell.jar dist/

#!/usr/bin/env bash
# Fetches the Petstore demo app and serves its REST API on http://localhost:3000/api/pets
#
# The app (github.com/ace-study-group/assignment-qa) serves its API with json-server, using the
# routes and data file from its repo. The load tests only need the API, so the front end isn't built.
#
# Usage: app/start-petstore-api.sh          (PORT=3001 app/start-petstore-api.sh for another port)
set -euo pipefail
cd "$(dirname "$0")"

APP_REPO="https://github.com/ace-study-group/assignment-qa.git"
APP_COMMIT="ad6f359eb06e5e565220bde704de593c24372a85"   # pinned so test runs are repeatable

if [ ! -d petstore/.git ]; then
  git clone --quiet "$APP_REPO" petstore
fi
git -C petstore checkout --quiet "$APP_COMMIT"

if [ -f package-lock.json ]; then
  npm ci --no-audit --no-fund
else
  npm install --no-audit --no-fund
fi

# Start each run from the app's original data. json-server writes changes to this copy.
cp petstore/src/server/db.json db.json

# No --watch: under load, json-server would keep reloading the file it is writing to.
# --quiet turns off the per-request log, which would otherwise print every load-test request.
exec npx json-server db.json \
  --routes petstore/src/server/routes.json \
  --port "${PORT:-3000}" \
  --quiet

#!/usr/bin/env bash
cd "$(dirname "$0")"

if [ ! -f src/main/resources/api-keys.txt ]; then
  cp src/main/resources/api-keys.txt.example src/main/resources/api-keys.txt
  echo
  echo " ============================================================"
  echo "  Created  src/main/resources/api-keys.txt"
  echo "  >> Open that file, paste your API key, and save it."
  echo "  >> Then run this script again."
  echo " ============================================================"
  echo
  exit 0
fi

echo "Starting ai.modeling on http://localhost:9090"
echo "(first run downloads Maven + dependencies - this can take a few minutes)"
exec ./mvnw spring-boot:run

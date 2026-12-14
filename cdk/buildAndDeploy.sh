#!/bin/sh
set -e
(cd ../agent && zb.sh)
mvn -DskipTests clean package && cdk deploy --outputs-file target/cdk-outputs.json

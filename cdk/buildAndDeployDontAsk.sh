#!/bin/sh
set -e
(cd ../agent && zb.sh)
mvn -DskipTests clean package && cdk deploy --all --require-approval=never --outputs-file target/cdk-outputs.json

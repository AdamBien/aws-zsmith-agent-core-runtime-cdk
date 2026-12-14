#!/bin/sh
set -e
echo "building agent"
cd agent && zb.sh
echo "building CDK"
cd ../cdk && mvn clean package && cdk deploy --all --require-approval=never
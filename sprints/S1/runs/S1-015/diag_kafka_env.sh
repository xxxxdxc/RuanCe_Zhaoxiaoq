#!/usr/bin/env bash
# S1-015 diagnostic: replicate run.sh's sourcing chain and show how the kafka
# bootstrap value expands with and without xdev's use_profile dev mapping.
cd "D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/s1015-candidate-src" || exit 1
set -a
. script/xaccount 2>/dev/null
. script/deploy/deploy.env
set +a
echo "no-useprofile: INFRA_KAFKA_HOSTS=[${INFRA_KAFKA_HOSTS-UNSET}] INFRA_KAFKA1_PORT=[${INFRA_KAFKA1_PORT-UNSET}]"
set -a
. script/deploy/env/core.env
set +a
echo "no-useprofile: SC_KAFKA_SERVERS=[$SC_KAFKA_SERVERS]"

. script/_deploy-common.sh
load_config
use_profile dev
set -a
. script/xaccount 2>/dev/null
. script/deploy/deploy.env
set +a
echo "with-useprofile: INFRA_KAFKA_HOSTS=[${INFRA_KAFKA_HOSTS-UNSET}] INFRA_KAFKA1_PORT=[${INFRA_KAFKA1_PORT-UNSET}]"
set -a
. script/deploy/env/core.env
set +a
echo "with-useprofile: SC_KAFKA_SERVERS=[$SC_KAFKA_SERVERS]"

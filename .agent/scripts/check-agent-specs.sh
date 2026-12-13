#!/bin/sh
set -eu

. "$(dirname "$0")/agent-common.sh"
agent_source_shell_env
agent_cd_repo_root
agent_require_command python3

exec python3 .please/rules/checks/agent-specs/check.py

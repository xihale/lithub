#!/usr/bin/env bash
set -euo pipefail

# Read-only drift verification for the xihale/lithub main branch Repository Ruleset.
# Compares the live GitHub ruleset from GET /repos/{owner}/{repo}/rulesets against
# the tracked JSON configuration in .github/rulesets/main-protection.json.

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"

REPO="xihale/lithub"
CONFIG_FILE="${REPO_ROOT}/.github/rulesets/main-protection.json"
LIVE_LIST_FILE=""
LIVE_DETAIL_FILE=""

usage() {
    cat <<'EOF'
Usage: check-main-ruleset.sh [options]

Options:
  --repo <owner/repo>         GitHub repository to inspect (default: xihale/lithub)
  --config <path>             Path to tracked ruleset JSON (default: .github/rulesets/main-protection.json)
  --live-list-file <path>     Read rulesets list JSON from a local file instead of the GitHub API (for testing)
  --live-detail-file <path>   Read ruleset detail JSON from a local file instead of the GitHub API (for testing)
  -h, --help                  Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --repo)
            REPO="${2:?Missing value for --repo}"
            shift 2
            ;;
        --config)
            CONFIG_FILE="${2:?Missing value for --config}"
            shift 2
            ;;
        --live-list-file)
            LIVE_LIST_FILE="${2:?Missing value for --live-list-file}"
            shift 2
            ;;
        --live-detail-file)
            LIVE_DETAIL_FILE="${2:?Missing value for --live-detail-file}"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            printf 'ERROR: Unknown option: %s\n' "$1" >&2
            usage >&2
            exit 2
            ;;
    esac
done

if ! command -v jq >/dev/null 2>&1; then
    printf 'ERROR: jq is required to verify ruleset configuration.\n' >&2
    exit 1
fi

if [[ ! -f "${CONFIG_FILE}" ]]; then
    printf 'ERROR: Tracked ruleset file not found: %s\n' "${CONFIG_FILE}" >&2
    exit 1
fi

if ! jq empty "${CONFIG_FILE}" >/dev/null 2>&1; then
    printf 'ERROR: Tracked ruleset file is not valid JSON: %s\n' "${CONFIG_FILE}" >&2
    exit 1
fi

fetch_github_api() {
    local endpoint="$1"
    local token="${GH_TOKEN:-${GITHUB_TOKEN:-}}"

    if command -v gh >/dev/null 2>&1 && { [[ -n "${token}" ]] || gh auth status >/dev/null 2>&1; }; then
        gh api \
            --header "Accept: application/vnd.github+json" \
            --header "X-GitHub-Api-Version: 2022-11-28" \
            "${endpoint}"
        return
    fi

    if ! command -v curl >/dev/null 2>&1; then
        printf 'ERROR: Neither authenticated gh CLI nor curl is available to query the GitHub API.\n' >&2
        return 1
    fi

    local curl_args=(
        -fsSL
        -H "Accept: application/vnd.github+json"
        -H "X-GitHub-Api-Version: 2022-11-28"
    )
    if [[ -n "${token}" ]]; then
        curl_args+=(-H "Authorization: Bearer ${token}")
    fi

    curl "${curl_args[@]}" "https://api.github.com${endpoint}"
}

TMP_DIR="$(mktemp -d)"
trap 'rm -rf "${TMP_DIR}"' EXIT

LIST_JSON="${TMP_DIR}/rulesets-list.json"
DETAIL_JSON="${TMP_DIR}/ruleset-detail.json"

if [[ -n "${LIVE_LIST_FILE}" ]]; then
    cp "${LIVE_LIST_FILE}" "${LIST_JSON}"
else
    if ! fetch_github_api "/repos/${REPO}/rulesets" > "${LIST_JSON}"; then
        printf 'ERROR: Failed to fetch rulesets from GET /repos/%s/rulesets\n' "${REPO}" >&2
        exit 1
    fi
fi

if ! jq -e 'type == "array"' "${LIST_JSON}" >/dev/null 2>&1; then
    printf 'ERROR: Unexpected response from GET /repos/%s/rulesets (expected JSON array):\n' "${REPO}" >&2
    cat "${LIST_JSON}" >&2
    exit 1
fi

EXPECTED_NAME="$(jq -r '.name' "${CONFIG_FILE}")"
EXPECTED_TARGET="$(jq -r '.target' "${CONFIG_FILE}")"

MATCH_COUNT="$(jq --arg name "${EXPECTED_NAME}" --arg target "${EXPECTED_TARGET}" \
    '[.[] | select(.name == $name and .target == $target)] | length' "${LIST_JSON}")"

if [[ "${MATCH_COUNT}" -eq 0 ]]; then
    printf 'DRIFT: No live ruleset named "%s" (target "%s") found in %s.\n' \
        "${EXPECTED_NAME}" "${EXPECTED_TARGET}" "${REPO}" >&2
    printf 'Apply the tracked ruleset with:\n' >&2
    printf '  gh api --method POST -H "Accept: application/vnd.github+json" -H "X-GitHub-Api-Version: 2022-11-28" /repos/%s/rulesets --input "%s"\n' \
        "${REPO}" "${CONFIG_FILE}" >&2
    exit 1
fi

if [[ "${MATCH_COUNT}" -gt 1 ]]; then
    printf 'DRIFT: Multiple live rulesets (%s) named "%s" (target "%s") found in %s.\n' \
        "${MATCH_COUNT}" "${EXPECTED_NAME}" "${EXPECTED_TARGET}" "${REPO}" >&2
    exit 1
fi

RULESET_ID="$(jq -r --arg name "${EXPECTED_NAME}" --arg target "${EXPECTED_TARGET}" \
    '.[] | select(.name == $name and .target == $target) | .id' "${LIST_JSON}")"

if [[ -n "${LIVE_DETAIL_FILE}" ]]; then
    cp "${LIVE_DETAIL_FILE}" "${DETAIL_JSON}"
else
    if ! fetch_github_api "/repos/${REPO}/rulesets/${RULESET_ID}" > "${DETAIL_JSON}"; then
        printf 'ERROR: Failed to fetch ruleset details from GET /repos/%s/rulesets/%s\n' \
            "${REPO}" "${RULESET_ID}" >&2
        exit 1
    fi
fi

if ! jq -e 'type == "object"' "${DETAIL_JSON}" >/dev/null 2>&1; then
    printf 'ERROR: Unexpected response from GET /repos/%s/rulesets/%s (expected JSON object).\n' \
        "${REPO}" "${RULESET_ID}" >&2
    exit 1
fi

drift=0
report_drift() {
    printf 'DRIFT: %s\n' "$1" >&2
    drift=1
}

compare_json_expr() {
    local label="$1"
    local expr="$2"
    local expected_val
    local actual_val

    expected_val="$(jq -cS "${expr}" "${CONFIG_FILE}")"
    actual_val="$(jq -cS "${expr}" "${DETAIL_JSON}")"

    if [[ "${expected_val}" != "${actual_val}" ]]; then
        report_drift "${label} mismatch (expected=${expected_val}, live=${actual_val})"
    fi
}

compare_json_expr "name" '.name'
compare_json_expr "target" '.target'
compare_json_expr "enforcement" '.enforcement'
compare_json_expr "bypass_actors" '(.bypass_actors // []) | sort_by(.actor_type, .actor_id, .bypass_mode)'
compare_json_expr "conditions.ref_name.include" '(.conditions.ref_name.include // []) | sort'
compare_json_expr "conditions.ref_name.exclude" '(.conditions.ref_name.exclude // []) | sort'
compare_json_expr "rule types" '[(.rules // [])[].type] | sort'

# Compare pull_request rule parameters defined in the tracked config.
expected_pr_params="$(jq -cS '((.rules // []) | map(select(.type == "pull_request")) | first | .parameters) // {}' "${CONFIG_FILE}")"
actual_pr_rule_count="$(jq '[(.rules // [])[] | select(.type == "pull_request")] | length' "${DETAIL_JSON}")"
if [[ "${expected_pr_params}" != "{}" && "${actual_pr_rule_count}" -eq 1 ]]; then
    while IFS= read -r key; do
        exp_v="$(jq -cS --arg k "${key}" '((.rules // []) | map(select(.type == "pull_request")) | first | .parameters[$k])' "${CONFIG_FILE}")"
        act_v="$(jq -cS --arg k "${key}" '((.rules // []) | map(select(.type == "pull_request")) | first | .parameters[$k])' "${DETAIL_JSON}")"
        if [[ "${exp_v}" != "${act_v}" ]]; then
            report_drift "pull_request.parameters.${key} mismatch (expected=${exp_v}, live=${act_v})"
        fi
    done < <(jq -r '((.rules // []) | map(select(.type == "pull_request")) | first | .parameters // {}) | keys[]' "${CONFIG_FILE}")
fi

# Compare required_status_checks rule parameters.
actual_rsc_rule_count="$(jq '[(.rules // [])[] | select(.type == "required_status_checks")] | length' "${DETAIL_JSON}")"
if [[ "${actual_rsc_rule_count}" -eq 1 ]]; then
    compare_json_expr \
        "required_status_checks.parameters.strict_required_status_checks_policy" \
        '((.rules // []) | map(select(.type == "required_status_checks")) | first | .parameters.strict_required_status_checks_policy)'
    compare_json_expr \
        "required_status_checks.parameters.do_not_enforce_on_create" \
        '((.rules // []) | map(select(.type == "required_status_checks")) | first | .parameters.do_not_enforce_on_create)'
    compare_json_expr \
        "required_status_checks.parameters.required_status_checks contexts" \
        '[((.rules // []) | map(select(.type == "required_status_checks")) | first | .parameters.required_status_checks // [])[].context] | sort'

    # If the tracked config pins a non-null integration_id for any check, enforce it too.
    while IFS= read -r check_entry; do
        ctx="$(jq -r '.context' <<<"${check_entry}")"
        exp_int="$(jq -c '.integration_id' <<<"${check_entry}")"
        if [[ "${exp_int}" != "null" ]]; then
            act_int="$(jq -c --arg ctx "${ctx}" \
                '((.rules // []) | map(select(.type == "required_status_checks")) | first | .parameters.required_status_checks // []) | map(select(.context == $ctx)) | first | .integration_id' \
                "${DETAIL_JSON}")"
            if [[ "${exp_int}" != "${act_int}" ]]; then
                report_drift "required_status_checks[${ctx}].integration_id mismatch (expected=${exp_int}, live=${act_int})"
            fi
        fi
    done < <(jq -c '((.rules // []) | map(select(.type == "required_status_checks")) | first | .parameters.required_status_checks // [])[]' "${CONFIG_FILE}")
fi

if [[ "${drift}" -ne 0 ]]; then
    printf '\nRuleset drift detected for %s (ruleset id=%s).\n' "${REPO}" "${RULESET_ID}" >&2
    printf 'To reconcile live settings with %s, a repository administrator can run:\n' "${CONFIG_FILE}" >&2
    printf '  gh api --method PUT -H "Accept: application/vnd.github+json" -H "X-GitHub-Api-Version: 2022-11-28" /repos/%s/rulesets/%s --input "%s"\n' \
        "${REPO}" "${RULESET_ID}" "${CONFIG_FILE}" >&2
    exit 1
fi

printf 'OK: Live ruleset "%s" (id=%s) on %s matches %s with zero drift.\n' \
    "${EXPECTED_NAME}" "${RULESET_ID}" "${REPO}" "${CONFIG_FILE}"

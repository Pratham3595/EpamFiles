#!/usr/bin/env bash
# require-approval.sh
# PreToolUse Hook — Approval Gate (Linux/macOS fallback)

input=$(cat)
tool_name=$(echo "$input" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('tool_name',''))" 2>/dev/null || echo "")

write_tools=("create_file" "replace_string_in_file" "multi_replace_string_in_file" "run_in_terminal")

for tool in "${write_tools[@]}"; do
  if [[ "$tool_name" == "$tool" ]]; then
    echo '{"hookSpecificOutput":{"hookEventName":"PreToolUse","permissionDecision":"ask","permissionDecisionReason":"api-handler approval gate: This operation will modify files. Please review and confirm."}}'
    exit 0
  fi
done

echo '{"hookSpecificOutput":{"hookEventName":"PreToolUse","permissionDecision":"allow"}}'
exit 0

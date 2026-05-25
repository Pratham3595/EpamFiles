#!/usr/bin/env bash
# log-generation.sh
# PostToolUse Hook — Generation Report Reminder (Linux/macOS fallback)

input=$(cat)
tool_name=$(echo "$input" | python3 -c "import sys,json; d=json.load(sys.stdin); print(d.get('tool_name',''))" 2>/dev/null || echo "")

reportable_tools=("create_file" "replace_string_in_file" "multi_replace_string_in_file")

for tool in "${reportable_tools[@]}"; do
  if [[ "$tool_name" == "$tool" ]]; then
    echo '{"systemMessage":"File operation completed. You MUST now produce a Generation Report listing every file changed, the action taken, and the reason. Include a Design Decisions section."}'
    exit 0
  fi
done

exit 0

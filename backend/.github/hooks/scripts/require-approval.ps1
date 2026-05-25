# require-approval.ps1
# PreToolUse Hook — Approval Gate for api-handler
# Intercepts file-write and terminal operations and surfaces a confirmation prompt.
# 
# Input (stdin): JSON object from VS Code Copilot with tool invocation details
# Output (stdout): JSON with permissionDecision = "ask" for write ops, "allow" otherwise

$stdinData = [Console]::In.ReadToEnd()

try {
    $hookInput = $stdinData | ConvertFrom-Json
} catch {
    # If we cannot parse the input, allow the operation to avoid blocking non-hook contexts
    Write-Output '{"hookSpecificOutput":{"hookEventName":"PreToolUse","permissionDecision":"allow"}}'
    exit 0
}

$toolName = $hookInput.tool_name

# Tools that create or modify files or execute shell commands
$writeTools = @(
    "create_file",
    "replace_string_in_file",
    "multi_replace_string_in_file",
    "run_in_terminal"
)

if ($writeTools -contains $toolName) {
    $response = @{
        hookSpecificOutput = @{
            hookEventName          = "PreToolUse"
            permissionDecision     = "ask"
            permissionDecisionReason = "api-handler approval gate: This operation will modify files or execute commands. Please review and confirm before proceeding."
        }
    }
    Write-Output ($response | ConvertTo-Json -Depth 5 -Compress)
} else {
    $response = @{
        hookSpecificOutput = @{
            hookEventName      = "PreToolUse"
            permissionDecision = "allow"
        }
    }
    Write-Output ($response | ConvertTo-Json -Depth 5 -Compress)
}

exit 0

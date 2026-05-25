# log-generation.ps1
# PostToolUse Hook — Generation Report Reminder for api-handler
# Injects a system message after file-write operations reminding the agent
# to produce a mandatory Generation Report.
#
# Input (stdin): JSON object from VS Code Copilot with tool result details
# Output (stdout): JSON with systemMessage to inject into the conversation

$stdinData = [Console]::In.ReadToEnd()

try {
    $hookInput = $stdinData | ConvertFrom-Json
} catch {
    exit 0
}

$toolName = $hookInput.tool_name

# Only inject the reminder after file-creation or file-edit operations
$reportableTools = @(
    "create_file",
    "replace_string_in_file",
    "multi_replace_string_in_file"
)

if ($reportableTools -contains $toolName) {
    $message = "File operation completed. You MUST now produce a Generation Report. " +
               "Format it as a markdown table listing: (1) every file changed, " +
               "(2) the action taken (Created/Modified/Deleted), and " +
               "(3) the reason for each change. Include a 'Design Decisions' section " +
               "for any architectural choices made."

    $response = @{
        systemMessage = $message
    }
    Write-Output ($response | ConvertTo-Json -Depth 3 -Compress)
}

exit 0

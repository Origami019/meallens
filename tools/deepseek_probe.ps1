[CmdletBinding()]
param(
    [string]$ImagePath = "C:\Users\Origami019\Downloads\1792826175814.jpg"
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

try {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 -bor [Net.SecurityProtocolType]::Tls13
} catch {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}

function Read-ApiKey {
    $secure = Read-Host "Paste DeepSeek API Key (input hidden, then Enter)" -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

function Repair-Utf8Mojibake {
    param([string]$Text)

    if ([string]::IsNullOrEmpty($Text)) { return $Text }
    if ($Text -notmatch '[\u00C0-\u00FF][\u0080-\u00BF]') { return $Text }

    $latin1 = $null
    try { $latin1 = [Text.Encoding]::GetEncoding(28591) } catch { }
    if ($null -eq $latin1) {
        try { $latin1 = [Text.Encoding]::Latin1 } catch { return $Text }
    }

    try {
        $bytes = $latin1.GetBytes($Text)
        return [Text.Encoding]::UTF8.GetString($bytes)
    } catch { return $Text }
}

function Get-MessageText {
    param($Value)

    if ($null -eq $Value) { return "" }
    if ($Value -is [string]) { return $Value }
    if ($Value -is [array]) {
        return ($Value | ForEach-Object {
            if ($_.text) { $_.text } else { [string]$_ }
        }) -join ""
    }
    if ($Value.text) { return [string]$Value.text }
    return [string]$Value
}

function Invoke-Ai {
    param(
        [string]$Tag,
        [string]$Model,
        [object[]]$Messages,
        [int]$MaxTokens,
        [hashtable]$Extra = @{}
    )

    $body = @{
        model       = $Model
        messages    = $Messages
        max_tokens  = $MaxTokens
        temperature = 0
    }

    foreach ($key in $Extra.Keys) {
        $body[$key] = $Extra[$key]
    }

    $json = $body | ConvertTo-Json -Depth 20 -Compress
    $sw = [Diagnostics.Stopwatch]::StartNew()

    try {
        $r = Invoke-RestMethod -Method Post -Uri "https://api.deepseek.com/v1/chat/completions" `
            -Headers @{ Authorization = "Bearer $script:DeepSeekKey" } `
            -ContentType "application/json; charset=utf-8" `
            -Body ([Text.Encoding]::UTF8.GetBytes($json)) `
            -TimeoutSec 180

        $sw.Stop()
        $msg = $r.choices[0].message
        $content = Repair-Utf8Mojibake (Get-MessageText $msg.content)
        $reasoning = Repair-Utf8Mojibake (Get-MessageText $msg.reasoning_content)
        $raw = $r | ConvertTo-Json -Depth 20 -Compress

        return [pscustomobject]@{
            Tag           = $Tag
            Model         = $Model
            OK            = $true
            HttpStatus    = 200
            Content       = $content
            Reasoning     = $reasoning
            ContentChars  = $content.Length
            ReasoningChars= $reasoning.Length
            FinishReason  = [string]$r.choices[0].finish_reason
            PromptTokens  = $r.usage.prompt_tokens
            CompletionTokens = $r.usage.completion_tokens
            LatencyMs     = [int]$sw.ElapsedMilliseconds
            Error         = ""
            RawJson       = $raw
        }
    } catch {
        $sw.Stop()
        $status = $null
        try {
            if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
        } catch { }

        $detail = $_.ErrorDetails.Message
        if ([string]::IsNullOrWhiteSpace($detail)) { $detail = $_.Exception.Message }
        $detail = Repair-Utf8Mojibake ([string]$detail)

        return [pscustomobject]@{
            Tag           = $Tag
            Model         = $Model
            OK            = $false
            HttpStatus    = $status
            Content       = ""
            Reasoning     = ""
            ContentChars  = 0
            ReasoningChars= 0
            FinishReason  = ""
            PromptTokens  = $null
            CompletionTokens = $null
            LatencyMs     = [int]$sw.ElapsedMilliseconds
            Error         = $detail
            RawJson       = ""
        }
    }
}

function Test-PlanJson {
    param([string]$Text)

    if ([string]::IsNullOrWhiteSpace($Text)) {
        return [pscustomobject]@{ RawValid=$false; ExtractedValid=$false; Meals=0; Options=""; Error="empty" }
    }

    $raw = $false; $extracted = $false; $obj = $null; $err = ""
    try { $obj = $Text | ConvertFrom-Json; $raw = $true }
    catch {
        $err = $_.Exception.Message
        $start = $Text.IndexOf('{'); $end = $Text.LastIndexOf('}')
        if ($start -ge 0 -and $end -gt $start) {
            try {
                $obj = $Text.Substring($start, $end - $start + 1) | ConvertFrom-Json
                $extracted = $true
                $err = ""
            } catch { $err = $_.Exception.Message }
        }
    }

    $meals = 0; $options = ""
    if ($raw -or $extracted) {
        try {
            $meals = @($obj.meals).Count
            $options = (@($obj.meals) | ForEach-Object { @($_.options).Count }) -join ','
        } catch { }
    }

    return [pscustomobject]@{ RawValid=$raw; ExtractedValid=$extracted; Meals=$meals; Options=$options; Error=$err }
}

$scriptRoot = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($scriptRoot)) { $scriptRoot = (Get-Location).Path }
$outDir = Join-Path $scriptRoot "m05_output"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

Write-Host ""
Write-Host "=== DeepSeek 思考模式探测 ===" -ForegroundColor Cyan

if (-not (Test-Path -LiteralPath $ImagePath)) { throw "图片不存在：$ImagePath" }
$imageItem = Get-Item -LiteralPath $ImagePath
$ext = $imageItem.Extension.ToLowerInvariant()
if ($ext -notin @('.jpg', '.jpeg', '.png')) { throw "只支持 JPG/PNG：$ext" }
$mime = if ($ext -eq '.png') { 'image/png' } else { 'image/jpeg' }
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($imageItem.FullName))

$script:DeepSeekKey = Read-ApiKey
if ($null -eq $script:DeepSeekKey) { $script:DeepSeekKey = "" }
$script:DeepSeekKey = $script:DeepSeekKey.Trim()
if ([string]::IsNullOrWhiteSpace($script:DeepSeekKey)) { throw "DeepSeek Key 为空" }

$textMessages = @(@{ role = "user"; content = "只回复 OK，不要解释，不要输出思考过程。" })

$imageMessages = @(@{
    role = "user"
    content = @(
        @{ type = "text"; text = "图里是什么食物？只回答名称。" },
        @{ type = "image_url"; image_url = @{ url = "data:$mime;base64,$b64" } }
    )
})

$planSystem = @'
你是减脂餐规划师。只输出一个 JSON 对象，不要 Markdown，不要解释。
为一天设计三餐，每餐 2 个可替换方案；每餐热量接近给定目标（±15%）。
严格避开 allergies 中的过敏原和 dislikes 中的食材。
严格输出以下字段，不要增加字段：
meals[3]{type,options[2]{title,kcal,protein_g,fat_g,carb_g,prep_min,ingredients[{name,grams}],steps[],why}}, daily_note
type 只能是 breakfast、lunch、dinner。
'@

$planUser = @'
{"date":"2026-10-24","meals":[{"type":"breakfast","kcal_target":627,"protein_target":42},{"type":"lunch","kcal_target":836,"protein_target":42},{"type":"dinner","kcal_target":627,"protein_target":42}],"allergies":["花生"],"dislikes":["香菜"],"max_prep_min":30,"cooking_skill":"BEGINNER","recent_dishes":[]}
'@

$planMessages = @(
    @{ role = "system"; content = $planSystem },
    @{ role = "user"; content = $planUser }
)

$variants = @(
    @{ Tag = "flash-thinking-disabled"; Model = "deepseek-flash";   Extra = @{ thinking = @{ type = "disabled" } } },
    @{ Tag = "flash-thinking-false";    Model = "deepseek-flash";   Extra = @{ thinking = $false } },
    @{ Tag = "flash-enable-thinking-false"; Model = "deepseek-flash"; Extra = @{ enable_thinking = $false } },
    @{ Tag = "flash-reasoning-none";    Model = "deepseek-flash";   Extra = @{ reasoning_effort = "none" } },
    @{ Tag = "flash-reasoning-minimal"; Model = "deepseek-flash";   Extra = @{ reasoning_effort = "minimal" } },
    @{ Tag = "flash-reasoning-low";     Model = "deepseek-flash";   Extra = @{ reasoning_effort = "low" } },
    @{ Tag = "flash-baseline";          Model = "deepseek-flash";   Extra = @{} },
    @{ Tag = "pro-baseline";            Model = "deepseek-v4-pro";  Extra = @{} }
)

$probeResults = @()
$winner = $null

foreach ($v in $variants) {
    Write-Host "探测 $($v.Tag) ..." -NoNewline
    $r = Invoke-Ai -Tag $v.Tag -Model $v.Model -Messages $textMessages -MaxTokens 400 -Extra $v.Extra
    $probeResults += $r

    $safe = $v.Tag -replace '[^A-Za-z0-9\-]', '_'
    if (-not [string]::IsNullOrWhiteSpace($r.RawJson)) {
        [IO.File]::WriteAllText((Join-Path $outDir "probe-$safe.raw.json"), $r.RawJson, (New-Object System.Text.UTF8Encoding($true)))
    }
    if (-not [string]::IsNullOrWhiteSpace($r.Content)) {
        [IO.File]::WriteAllText((Join-Path $outDir "probe-$safe.content.txt"), $r.Content, (New-Object System.Text.UTF8Encoding($true)))
    }
    if (-not [string]::IsNullOrWhiteSpace($r.Reasoning)) {
        [IO.File]::WriteAllText((Join-Path $outDir "probe-$safe.reasoning.txt"), $r.Reasoning, (New-Object System.Text.UTF8Encoding($true)))
    }

    if ($r.OK -and -not [string]::IsNullOrWhiteSpace($r.Content)) {
        $winner = $v
        Write-Host " 可用（content $($r.ContentChars) 字，reasoning $($r.ReasoningChars) 字）" -ForegroundColor Green
        break
    }

    if ($r.OK) {
        Write-Host " 200 但 content 为空（reasoning $($r.ReasoningChars) 字，finish=$($r.FinishReason)）" -ForegroundColor Yellow
    } else {
        Write-Host " 失败（HTTP $($r.HttpStatus)）" -ForegroundColor Red
    }

    Start-Sleep -Milliseconds 600
}

$winnerImage = $null
$winnerPlan = $null

if ($null -ne $winner) {
    Write-Host ""
    Write-Host "用 $($winner.Tag) 测试图片..." -NoNewline
    $winnerImage = Invoke-Ai -Tag "$($winner.Tag)-image" -Model $winner.Model -Messages $imageMessages -MaxTokens 300 -Extra $winner.Extra
    if ($winnerImage.OK -and -not [string]::IsNullOrWhiteSpace($winnerImage.Content)) {
        Write-Host " OK：$($winnerImage.Content)" -ForegroundColor Green
    } else {
        Write-Host " 失败/空（HTTP $($winnerImage.HttpStatus)）" -ForegroundColor Red
    }

    Write-Host "用 $($winner.Tag) 测试三餐..." -NoNewline
    $winnerPlan = Invoke-Ai -Tag "$($winner.Tag)-plan" -Model $winner.Model -Messages $planMessages -MaxTokens 5000 -Extra $winner.Extra
    if ($winnerPlan.OK -and -not [string]::IsNullOrWhiteSpace($winnerPlan.Content)) {
        $parsed = Test-PlanJson -Text $winnerPlan.Content
        Write-Host " OK（JSON raw=$($parsed.RawValid), extracted=$($parsed.ExtractedValid), meals=$($parsed.Meals), options=$($parsed.Options)）" -ForegroundColor Green
        [IO.File]::WriteAllText((Join-Path $outDir "probe-plan.json"), $winnerPlan.Content, (New-Object System.Text.UTF8Encoding($true)))
        $winnerPlan | Add-Member -NotePropertyName PlanRawValid -NotePropertyValue $parsed.RawValid
        $winnerPlan | Add-Member -NotePropertyName PlanExtractedValid -NotePropertyValue $parsed.ExtractedValid
        $winnerPlan | Add-Member -NotePropertyName PlanMeals -NotePropertyValue $parsed.Meals
        $winnerPlan | Add-Member -NotePropertyName PlanOptions -NotePropertyValue $parsed.Options
    } else {
        Write-Host " 失败/空（HTTP $($winnerPlan.HttpStatus)）" -ForegroundColor Red
    }
} else {
    Write-Host ""
    Write-Host "所有思考模式变体都没有拿到非空 content。" -ForegroundColor Red
}

Write-Host ""
Write-Host "=== 探测汇总 ===" -ForegroundColor Cyan
$probeResults | Format-Table Tag, Model, OK, HttpStatus, ContentChars, ReasoningChars, FinishReason, LatencyMs, PromptTokens, CompletionTokens -AutoSize

if ($null -ne $winnerImage -or $null -ne $winnerPlan) {
    $extraResults = @()
    if ($null -ne $winnerImage) { $extraResults += $winnerImage }
    if ($null -ne $winnerPlan) { $extraResults += $winnerPlan }
    $extraResults | Format-Table Tag, Model, OK, HttpStatus, ContentChars, LatencyMs, PromptTokens, CompletionTokens -AutoSize
}

$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("# DeepSeek 思考模式探测报告")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("- 时间：$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
[void]$sb.AppendLine("- PowerShell：$($PSVersionTable.PSVersion)")
[void]$sb.AppendLine("- 图片：$($imageItem.FullName)（$([math]::Round($imageItem.Length / 1MB, 2)) MB）")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("## 文字探测")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("| 变体 | 模型 | OK | HTTP | content字数 | reasoning字数 | finish | 延迟ms | 输入tokens | 输出tokens | 错误 |")
[void]$sb.AppendLine("|---|---|---|---|---|---|---|---|---|---|---|")

foreach ($r in $probeResults) {
    $err = ([string]$r.Error).Replace("|", "\|").Replace("`r", " ").Replace("`n", " ")
    [void]$sb.AppendLine("| $($r.Tag) | $($r.Model) | $($r.OK) | $($r.HttpStatus) | $($r.ContentChars) | $($r.ReasoningChars) | $($r.FinishReason) | $($r.LatencyMs) | $($r.PromptTokens) | $($r.CompletionTokens) | $err |")
}

[void]$sb.AppendLine("")
[void]$sb.AppendLine("## 结果")
[void]$sb.AppendLine("")

if ($null -ne $winner) {
    [void]$sb.AppendLine("- 可用变体：**$($winner.Tag)** / 模型：$($winner.Model)")
} else {
    [void]$sb.AppendLine("- 没有变体返回非空 content。")
}

if ($null -ne $winnerImage) {
    [void]$sb.AppendLine("- 图片：HTTP $($winnerImage.HttpStatus)，content $($winnerImage.ContentChars) 字，reasoning $($winnerImage.ReasoningChars) 字")
    if ($winnerImage.ContentChars -gt 0) {
        [void]$sb.AppendLine("  - 回复：$($winnerImage.Content)")
    }
}

if ($null -ne $winnerPlan) {
    [void]$sb.AppendLine("- 三餐：HTTP $($winnerPlan.HttpStatus)，content $($winnerPlan.ContentChars) 字，reasoning $($winnerPlan.ReasoningChars) 字")
    $p = $winnerPlan.PSObject.Properties
    if ($p.Name -contains "PlanMeals") {
        [void]$sb.AppendLine("  - JSON：raw=$($winnerPlan.PlanRawValid)，extracted=$($winnerPlan.PlanExtractedValid)，meals=$($winnerPlan.PlanMeals)，options=$($winnerPlan.PlanOptions)")
    }
}

[void]$sb.AppendLine("")
[void]$sb.AppendLine("## 原始响应")
[void]$sb.AppendLine("")
foreach ($r in $probeResults) {
    [void]$sb.AppendLine("")
    [void]$sb.AppendLine("### $($r.Tag)")
    [void]$sb.AppendLine("")
    [void]$sb.AppendLine("- finish：$($r.FinishReason) / content：$($r.ContentChars) 字 / reasoning：$($r.ReasoningChars) 字")
    if (-not [string]::IsNullOrWhiteSpace($r.Content)) {
        $preview = $r.Content
        if ($preview.Length -gt 500) { $preview = $preview.Substring(0, 500) + "..." }
        [void]$sb.AppendLine("- content 预览：")
        [void]$sb.AppendLine('```text')
        [void]$sb.AppendLine($preview)
        [void]$sb.AppendLine('```')
    }
    if (-not [string]::IsNullOrWhiteSpace($r.Reasoning)) {
        $preview = $r.Reasoning
        if ($preview.Length -gt 500) { $preview = $preview.Substring(0, 500) + "..." }
        [void]$sb.AppendLine("- reasoning 预览：")
        [void]$sb.AppendLine('```text')
        [void]$sb.AppendLine($preview)
        [void]$sb.AppendLine('```')
    }
    if (-not [string]::IsNullOrWhiteSpace($r.Error)) {
        [void]$sb.AppendLine("- 错误：$($r.Error)")
    }
}

$reportPath = Join-Path $outDir "m05_report_deepseek_probe.md"
[IO.File]::WriteAllText($reportPath, $sb.ToString(), (New-Object System.Text.UTF8Encoding($true)))

Write-Host ""
Write-Host "报告：$reportPath" -ForegroundColor Green
Write-Host "请回到对话，说：探测完了。不要发 Key。" -ForegroundColor Yellow

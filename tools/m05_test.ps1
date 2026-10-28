[CmdletBinding()]
param(
    [string]$ImagePath = "C:\Users\Origami019\Downloads\1792826175814.jpg",
    [switch]$DeepSeekOnly
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

try {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 -bor [Net.SecurityProtocolType]::Tls13
} catch {
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
}

function Read-ApiKey {
    param([string]$Name)

    $secure = Read-Host "Paste $Name API Key (input hidden, then Enter)" -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    }
}

function Esc {
    param($Value)

    if ($null -eq $Value) { return "" }
    return ([string]$Value).Replace("|", "\|").Replace("`r", " ").Replace("`n", " ")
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
    } catch {
        return $Text
    }
}

function Invoke-Chat {
    param(
        [pscustomobject]$Provider,
        [object[]]$Messages,
        [int]$MaxTokens = 20,
        [string]$Role = "chat"
    )

    $body = @{
        model       = $Provider.Model
        messages    = $Messages
        max_tokens  = $MaxTokens
        temperature = 0
    }

    if ($Provider.Name -eq "DeepSeek") {
        $body["thinking"] = @{ type = "disabled" }
    }

    $body = $body | ConvertTo-Json -Depth 20 -Compress

    $sw = [Diagnostics.Stopwatch]::StartNew()

    try {
        $r = Invoke-RestMethod -Method Post -Uri $Provider.Uri `
            -Headers @{ Authorization = "Bearer $($Provider.Key)" } `
            -ContentType "application/json; charset=utf-8" `
            -Body ([Text.Encoding]::UTF8.GetBytes($body)) `
            -TimeoutSec 180

        $sw.Stop()
        $content = $r.choices[0].message.content

        if ($null -eq $content) {
            $content = ""
        } elseif ($content -isnot [string]) {
            if ($content -is [array]) {
                $content = ($content | ForEach-Object {
                    if ($_.text) { $_.text } else { [string]$_ }
                }) -join ""
            } elseif ($content.text) {
                $content = [string]$content.text
            } else {
                $content = ($content | ConvertTo-Json -Depth 10 -Compress)
            }
        }

        $content = Repair-Utf8Mojibake ([string]$content)

        return [pscustomobject]@{
            Provider         = $Provider.Name
            Role             = $Role
            Model            = $Provider.Model
            OK               = $true
            HttpStatus       = 200
            FinishReason     = $r.choices[0].finish_reason
            Reply            = [string]$content
            PromptTokens     = $r.usage.prompt_tokens
            CompletionTokens = $r.usage.completion_tokens
            LatencyMs        = [int]$sw.ElapsedMilliseconds
            Error            = ""
            Note             = ""
        }
    } catch {
        $sw.Stop()
        $status = $null
        try {
            if ($_.Exception.Response) {
                $status = [int]$_.Exception.Response.StatusCode
            }
        } catch { }

        $detail = $_.ErrorDetails.Message
        if ([string]::IsNullOrWhiteSpace($detail)) {
            $detail = $_.Exception.Message
        }
        $detail = Repair-Utf8Mojibake ([string]$detail)

        return [pscustomobject]@{
            Provider         = $Provider.Name
            Role             = $Role
            Model            = $Provider.Model
            OK               = $false
            HttpStatus       = $status
            FinishReason     = ""
            Reply            = ""
            PromptTokens     = $null
            CompletionTokens = $null
            LatencyMs        = [int]$sw.ElapsedMilliseconds
            Error            = ([string]$detail).Trim()
            Note             = ""
        }
    }
}

function Test-PlanJson {
    param([string]$Text)

    if ([string]::IsNullOrWhiteSpace($Text)) {
        return [pscustomobject]@{
            RawValid = $false; ExtractedValid = $false; MealCount = 0; OptionCounts = ""; Error = "empty reply"
        }
    }

    $raw = $false
    $extracted = $false
    $obj = $null
    $err = ""

    try {
        $obj = $Text | ConvertFrom-Json
        $raw = $true
    } catch {
        $err = $_.Exception.Message
        $start = $Text.IndexOf('{')
        $end = $Text.LastIndexOf('}')
        if ($start -ge 0 -and $end -gt $start) {
            $candidate = $Text.Substring($start, $end - $start + 1)
            try {
                $obj = $candidate | ConvertFrom-Json
                $extracted = $true
                $err = ""
            } catch {
                $err = $_.Exception.Message
            }
        }
    }

    $meals = 0
    $options = ""

    if ($raw -or $extracted) {
        try {
            $meals = @($obj.meals).Count
            $options = (@($obj.meals) | ForEach-Object { @($_.options).Count }) -join ','
        } catch { }
    }

    return [pscustomobject]@{
        RawValid       = $raw
        ExtractedValid = $extracted
        MealCount      = $meals
        OptionCounts   = $options
        Error          = $err
    }
}

function New-SkipResult {
    param(
        [pscustomobject]$Provider,
        [string]$Role,
        [string]$Reason
    )

    return [pscustomobject]@{
        Provider         = $Provider.Name
        Role             = $Role
        Model            = $Provider.Model
        OK               = $false
        HttpStatus       = $null
        FinishReason     = ""
        Reply            = ""
        PromptTokens     = $null
        CompletionTokens = $null
        LatencyMs        = 0
        Error            = "SKIPPED: $Reason"
        Note             = ""
    }
}

$scriptRoot = $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($scriptRoot)) {
    $scriptRoot = (Get-Location).Path
}
$outDir = Join-Path $scriptRoot "m05_output"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

Write-Host ""
Write-Host "=== MealLens M0.5 一键测试 ===" -ForegroundColor Cyan
Write-Host "图片：$ImagePath"
Write-Host "输出：$outDir"
Write-Host ""

if (-not (Test-Path -LiteralPath $ImagePath)) {
    throw "图片不存在：$ImagePath。请确认路径，或修改脚本里的 `$ImagePath。"
}

$imageItem = Get-Item -LiteralPath $ImagePath
$ext = $imageItem.Extension.ToLowerInvariant()

if ($ext -notin @('.jpg', '.jpeg', '.png')) {
    throw "只支持 JPG/PNG，当前是 $ext。请先另存为 JPG。"
}
if ($imageItem.Length -gt 8MB) {
    throw "图片大于 8MB，请先裁小到 1MB 左右。"
}
if ($imageItem.Length -gt 1MB) {
    Write-Host "提示：图片大于 1MB，请求会慢一些。" -ForegroundColor Yellow
}

$mime = if ($ext -eq '.png') { 'image/png' } else { 'image/jpeg' }
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($imageItem.FullName))

Write-Host "图片大小：$([math]::Round($imageItem.Length / 1MB, 2)) MB" -ForegroundColor Green
Write-Host ""

$deepKey = Read-ApiKey "DeepSeek"
$qwenKey = ""
if (-not $DeepSeekOnly) {
    $qwenKey = Read-ApiKey "Qwen (DashScope)"
}
if ($null -eq $deepKey) { $deepKey = "" }
if ($null -eq $qwenKey) { $qwenKey = "" }
$deepKey = $deepKey.Trim()
$qwenKey = $qwenKey.Trim()

$providers = @()

if (-not [string]::IsNullOrWhiteSpace($deepKey)) {
    $providers += [pscustomobject]@{
        Name          = "DeepSeek"
        Uri           = "https://api.deepseek.com/v1/chat/completions"
        Model         = "deepseek-flash"
        FallbackModel = "deepseek-v4-pro"
        Key           = $deepKey
    }
}

if (-not [string]::IsNullOrWhiteSpace($qwenKey)) {
    $providers += [pscustomobject]@{
        Name          = "Qwen"
        Uri           = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions"
        Model         = "qwen3-omni-flash"
        FallbackModel = ""
        Key           = $qwenKey
    }
}

if ($providers.Count -eq 0) {
    throw "没有可用的 Key；至少填一个。"
}

$textMessages = @(
    @{ role = "user"; content = "回复 OK" }
)

$imageMessages = @(
    @{
        role    = "user"
        content = @(
            @{ type = "text"; text = "图里是什么食物？只回答名称。" },
            @{ type = "image_url"; image_url = @{ url = "data:$mime;base64,$b64" } }
        )
    }
)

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

$results = @()

foreach ($provider in $providers) {
    Write-Host ""
    Write-Host "=== $($provider.Name) ===" -ForegroundColor Cyan

    Write-Host "文字测试..." -NoNewline
    $text = Invoke-Chat -Provider $provider -Messages $textMessages -MaxTokens 5 -Role "text"

    if (-not $text.OK -and ($text.HttpStatus -eq 404 -or $text.HttpStatus -eq 400) -and -not [string]::IsNullOrWhiteSpace($provider.FallbackModel)) {
        $oldModel = $provider.Model
        $provider.Model = $provider.FallbackModel
        Write-Host " 404，改用备用模型..." -NoNewline
        $text = Invoke-Chat -Provider $provider -Messages $textMessages -MaxTokens 5 -Role "text"
        $text.Note = "主模型 $oldModel 返回 404，已改用 $($provider.Model)"
    }

    $results += $text
    if ($text.OK) {
        Write-Host " OK" -ForegroundColor Green
    } else {
        Write-Host " 失败（HTTP $($text.HttpStatus)）" -ForegroundColor Red
    }

    if (-not $text.OK) {
        $reason = "文字测试未通过"
        $results += New-SkipResult -Provider $provider -Role "image" -Reason $reason
        $results += New-SkipResult -Provider $provider -Role "plan" -Reason $reason
        continue
    }

    Write-Host "图片测试..." -NoNewline
    $img = Invoke-Chat -Provider $provider -Messages $imageMessages -MaxTokens 30 -Role "image"
    $results += $img
    if ($img.OK) {
        Write-Host " OK" -ForegroundColor Green
    } else {
        Write-Host " 失败（HTTP $($img.HttpStatus)）" -ForegroundColor Red
    }

    Write-Host "三餐 JSON 测试..." -NoNewline
    $planMax = if ($provider.Name -eq "DeepSeek") { 4000 } else { 2000 }
    $plan = Invoke-Chat -Provider $provider -Messages $planMessages -MaxTokens $planMax -Role "plan"
    if ($plan.OK) {
        $parsed = Test-PlanJson -Text $plan.Reply
        $plan.Note = "JSON raw=$($parsed.RawValid); extracted=$($parsed.ExtractedValid); meals=$($parsed.MealCount); options=$($parsed.OptionCounts)"
        Write-Host " OK" -ForegroundColor Green
    } else {
        Write-Host " 失败（HTTP $($plan.HttpStatus)）" -ForegroundColor Red
    }
    $results += $plan

    Start-Sleep -Milliseconds 800
}

foreach ($r in $results) {
    if (-not [string]::IsNullOrWhiteSpace($r.Reply)) {
        $safe = ($r.Provider + "-" + $r.Role) -replace '[^A-Za-z0-9\-]', '_'
        $replyExt = if ($r.Role -eq "plan") { "json" } else { "txt" }
        $replyPath = Join-Path $outDir ("reply-$safe.$replyExt")
        [IO.File]::WriteAllText($replyPath, $r.Reply, (New-Object System.Text.UTF8Encoding($true)))
    }
}

Write-Host ""
Write-Host "=== 汇总 ===" -ForegroundColor Cyan
$results | Format-Table Provider, Role, Model, OK, HttpStatus, LatencyMs, PromptTokens, CompletionTokens, Note -AutoSize

$errorResults = @($results | Where-Object { -not $_.OK -and $_.Error -and $_.Error -notlike "SKIPPED*" })
if ($errorResults.Count -gt 0) {
    Write-Host ""
    Write-Host "=== 错误详情 ===" -ForegroundColor Yellow
    foreach ($e in $errorResults) {
        Write-Host "[$($e.Provider)/$($e.Role)] HTTP $($e.HttpStatus)：$(Esc $e.Error)" -ForegroundColor Red
    }
}

$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("# MealLens M0.5 实测报告")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("- 时间：$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')")
[void]$sb.AppendLine("- PowerShell：$($PSVersionTable.PSVersion)")
[void]$sb.AppendLine("- 图片：$($imageItem.FullName)（$([math]::Round($imageItem.Length / 1MB, 2)) MB）")
[void]$sb.AppendLine("- 输出目录：$outDir")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("## 汇总")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("| Provider | Role | Model | OK | HTTP | 延迟ms | 输入tokens | 输出tokens | 备注 |")
[void]$sb.AppendLine("|---|---|---|---|---|---|---|---|---|")

foreach ($r in $results) {
    [void]$sb.AppendLine("| $(Esc $r.Provider) | $(Esc $r.Role) | $(Esc $r.Model) | $($r.OK) | $(Esc $r.HttpStatus) | $($r.LatencyMs) | $(Esc $r.PromptTokens) | $(Esc $r.CompletionTokens) | $(Esc $r.Note) |")
}

[void]$sb.AppendLine("")
[void]$sb.AppendLine("## 明细")

foreach ($r in $results) {
    [void]$sb.AppendLine("")
    [void]$sb.AppendLine("### $($r.Provider) · $($r.Role)")
    [void]$sb.AppendLine("")
    [void]$sb.AppendLine("- OK：$($r.OK) / HTTP：$($r.HttpStatus) / 模型：$($r.Model)")
    [void]$sb.AppendLine("- 延迟：$($r.LatencyMs) ms / tokens：$($r.PromptTokens) → $($r.CompletionTokens)")
    if (-not [string]::IsNullOrWhiteSpace($r.Note)) {
        [void]$sb.AppendLine("- 备注：$(Esc $r.Note)")
    }
    if (-not [string]::IsNullOrWhiteSpace($r.Error)) {
        [void]$sb.AppendLine("- 错误：$(Esc $r.Error)")
    }
    if (-not [string]::IsNullOrWhiteSpace($r.Reply)) {
        $preview = $r.Reply
        if ($preview.Length -gt 800) {
            $preview = $preview.Substring(0, 800) + "..."
        }
        [void]$sb.AppendLine("- 回复预览：")
        [void]$sb.AppendLine("")
        [void]$sb.AppendLine('```text')
        [void]$sb.AppendLine($preview)
        [void]$sb.AppendLine('```')
    }
}

$reportName = if ($DeepSeekOnly) { "m05_report_deepseek.md" } else { "m05_report.md" }
$reportPath = Join-Path $outDir $reportName
[IO.File]::WriteAllText($reportPath, $sb.ToString(), (New-Object System.Text.UTF8Encoding($true)))

Write-Host ""
Write-Host "报告已生成：$reportPath" -ForegroundColor Green
Write-Host "原始回复目录：$outDir" -ForegroundColor Green
Write-Host ""
Write-Host "请回到对话，对 Agent 说：跑完了。不要发 Key。" -ForegroundColor Yellow

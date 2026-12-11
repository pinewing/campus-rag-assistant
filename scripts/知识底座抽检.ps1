# 知识底座抽检脚本
# 用途：随机/固定抽 20 个问题调用问答接口，检查“答案是否有出处、是否命中预期知识点关键词”，生成抽检报告。
# 运行：pwsh -File .\scripts\知识底座抽检.ps1

param(
    [string]$Base = "http://localhost:8080",
    [string]$OutFile = "docs\知识底座\抽检报告.md"
)

$ErrorActionPreference = "Stop"

function Post-Json($url, $json, $token) {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    $headers = @{}
    if ($token) { $headers["X-Token"] = $token }
    return Invoke-RestMethod -Uri $url -Method Post -ContentType "application/json; charset=utf-8" -Body $bytes -Headers $headers
}

# 20 个抽检问题：问题 + 预期关键词（用于自动判断是否答到点上）
$cases = @(
    @{ q = "进程和线程的核心区别是什么？"; k = @("资源分配", "调度", "地址空间") },
    @{ q = "死锁产生的四个必要条件是什么？"; k = @("互斥", "占有且等待", "不可剥夺", "循环等待") },
    @{ q = "银行家算法属于死锁预防还是死锁避免？"; k = @("避免", "安全") },
    @{ q = "死锁、活锁、饥饿有什么区别？"; k = @("死锁", "活锁", "饥饿") },
    @{ q = "虚拟存储依赖什么原理，页面置换的作用是什么？"; k = @("局部性", "页面置换") },
    @{ q = "TCP 三次握手的过程是怎样的？"; k = @("SYN", "ACK", "ESTABLISHED") },
    @{ q = "为什么 TCP 建立连接要三次而不是两次？"; k = @("两次", "滞留") },
    @{ q = "TCP 与 UDP 的主要区别是什么？"; k = @("面向连接", "可靠", "无连接") },
    @{ q = "路由器与交换机分别工作在哪一层？"; k = @("网络层", "数据链路层") },
    @{ q = "HTTPS 相比 HTTP 多了什么？"; k = @("TLS", "加密") },
    @{ q = "快速排序的平均与最坏时间复杂度分别是多少？"; k = @("n log n", "n²") },
    @{ q = "二分查找的使用前提是什么？"; k = @("有序", "log n") },
    @{ q = "栈和队列的区别是什么？"; k = @("后进先出", "先进先出") },
    @{ q = "Dijkstra 与 Floyd 算法分别解决什么问题？"; k = @("单源", "多源") },
    @{ q = "事务的 ACID 分别指什么？"; k = @("原子性", "一致性", "隔离性", "持久性") },
    @{ q = "主键和外键的区别是什么？"; k = @("唯一", "参照") },
    @{ q = "索引能加快查询，为什么不能建太多？"; k = @("空间", "维护") },
    @{ q = "Cache 为什么能提高访问速度？"; k = @("局部性", "主存") },
    @{ q = "RISC 与 CISC 的主要差别是什么？"; k = @("指令", "流水线") },
    @{ q = "黑盒测试与白盒测试的区别是什么？"; k = @("需求", "代码结构") }
)

$token = (Post-Json "$Base/api/auth/login" '{"username":"stu01","password":"123456"}' $null).data.token

$rows = @()
$pass = 0
$i = 0
foreach ($c in $cases) {
    $i++
    $body = @{ question = $c.q; useRemoteLlm = $false } | ConvertTo-Json
    $resp = Post-Json "$Base/api/chat/ask" $body $token
    $answer = $resp.data.answer
    $sources = $resp.data.sources

    $locator = "-"
    if ($sources -and $sources.Count -gt 0) {
        $locator = $sources[0].locator
    }
    $hasSource = ($sources -and $sources.Count -gt 0 -and $locator -and $locator -ne "-")

    $hit = 0
    foreach ($kw in $c.k) {
        if ($answer -like "*$kw*") { $hit++ }
    }
    $kwRate = if ($c.k.Count -gt 0) { [math]::Round($hit / $c.k.Count * 100) } else { 100 }

    $ok = $hasSource -and ($kwRate -ge 60)
    if ($ok) { $pass++ }

    $summary = ($answer -replace "\s+", " ")
    if ($summary.Length -gt 90) { $summary = $summary.Substring(0, 90) + "…" }

    $rows += [pscustomobject]@{
        No        = $i
        Question  = $c.q
        Locator   = $locator
        Keyword   = "$hit/$($c.k.Count)（$kwRate%）"
        Pass      = if ($ok) { "通过" } else { "待改进" }
        Summary   = $summary
    }
}

$date = Get-Date -Format "yyyy-MM-dd HH:mm"
$sb = New-Object System.Text.StringBuilder
[void]$sb.AppendLine("# 知识底座抽检报告")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("- 抽检时间：$date")
[void]$sb.AppendLine("- 接口：``POST /api/chat/ask``（本地兜底模式，useRemoteLlm=false）")
[void]$sb.AppendLine("- 样本：固定 20 题，覆盖操作系统、计算机网络、数据结构与算法、数据库、计算机组成原理、软件工程")
[void]$sb.AppendLine("- 判定口径：① 回答必须带出处（资料 · 小节 · 行号）；② 回答命中该题预期关键词 ≥60%")
[void]$sb.AppendLine("- 结果：**$pass / 20 通过**（通过率 $([math]::Round($pass / 20 * 100))%）")
[void]$sb.AppendLine("")
[void]$sb.AppendLine("| 序号 | 问题 | 出处（资料 · 小节 · 行号） | 关键词命中 | 判定 |")
[void]$sb.AppendLine("| --- | --- | --- | --- | --- |")
foreach ($r in $rows) {
    [void]$sb.AppendLine("| $($r.No) | $($r.Question) | $($r.Locator) | $($r.Keyword) | $($r.Pass) |")
}
[void]$sb.AppendLine("")
[void]$sb.AppendLine("## 答案摘要")
[void]$sb.AppendLine("")
foreach ($r in $rows) {
    [void]$sb.AppendLine("$($r.No). **$($r.Question)**")
    [void]$sb.AppendLine("   - 出处：$($r.Locator)")
    [void]$sb.AppendLine("   - 摘要：$($r.Summary)")
}

$dir = Split-Path -Parent $OutFile
if ($dir -and -not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
[System.IO.File]::WriteAllText((Join-Path (Get-Location) $OutFile), $sb.ToString(), (New-Object System.Text.UTF8Encoding($false)))

Write-Output ("抽检完成：$pass / 20 通过，报告已写入 $OutFile")
$rows | Format-Table No, Keyword, Pass -AutoSize
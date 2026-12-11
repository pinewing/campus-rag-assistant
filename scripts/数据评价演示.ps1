# 数据与评价演示脚本：造一批问答、评价、转人工与抽检记录，并生成 1 页周报
# 用法：pwsh -NoProfile -File .\scripts\数据评价演示.ps1
$ErrorActionPreference = "Stop"
$base = "http://localhost:8080"

function Post-Json($url, $obj, $token) {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes(($obj | ConvertTo-Json -Depth 6))
    $headers = @{}
    if ($token) { $headers["X-Token"] = $token }
    return Invoke-RestMethod -Uri "$base$url" -Method Post -Body $bytes -ContentType "application/json; charset=utf-8" -Headers $headers
}

function Get-Json($url, $token) {
    return Invoke-RestMethod -Uri "$base$url" -Headers @{ "X-Token" = $token }
}

function Login($u) {
    (Post-Json "/api/auth/login" @{ username = $u; password = "123456" } $null).data.token
}

$stu = Login "stu01"
$tea = Login "tea01"

# 一周内的提问（含重复提问），返回 qaId
$questions = @(
    "死锁产生的四个必要条件是什么？",
    "栈和队列的区别是什么？",
    "进程和线程的核心区别是什么？",
    "死锁产生的四个必要条件是什么？",
    "索引能加快查询，为什么不能建太多？",
    "栈和队列的区别是什么？",
    "HTTPS 相比 HTTP 多了什么？",
    "页面置换算法有哪些？",
    "快速排序的基本思想是什么？",
    "二分查找的使用前提是什么？",
    "什么是量子计算？",
    "什么是死锁？"
)

$ids = @{}
foreach ($q in $questions) {
    $r = Post-Json "/api/chat/ask" @{ question = $q; useRemoteLlm = $false } $stu
    $ids[$q] = $r.data.qaId
    Write-Output ("提问：" + $q + " -> qaId " + $r.data.qaId)
}

# 学生评价：好评 6 条，差评 2 条
foreach ($q in @("死锁产生的四个必要条件是什么？", "栈和队列的区别是什么？", "进程和线程的核心区别是什么？",
        "索引能加快查询，为什么不能建太多？", "HTTPS 相比 HTTP 多了什么？", "二分查找的使用前提是什么？")) {
    Post-Json "/api/chat/feedback" @{ qaId = $ids[$q]; rating = 1; comment = "答案有用" } $stu | Out-Null
}
Post-Json "/api/chat/feedback" @{ qaId = $ids["什么是量子计算？"]; rating = -1; comment = "没答出内容" } $stu | Out-Null
Post-Json "/api/chat/feedback" @{ qaId = $ids["快速排序的基本思想是什么？"]; rating = -1; comment = "只说了复杂度，没说清怎么划分" } $stu | Out-Null

# 转人工 2 条
Post-Json "/api/chat/handoff" @{ qaId = $ids["什么是量子计算？"]; reason = "超出课程范围，想请老师推荐资料" } $stu | Out-Null
Post-Json "/api/chat/handoff" @{ qaId = $ids["页面置换算法有哪些？"]; reason = "资料只给了分类，想要具体例子" } $stu | Out-Null

# 教师抽检 10 条：8 准确、2 不准确
$samples = (Get-Json "/api/teach/review-samples?days=30&limit=10" $tea).data
$i = 0
foreach ($s in $samples) {
    $i++
    $verdict = if ($s.question -match "量子计算|快速排序") { "inaccurate" } else { "accurate" }
    $note = if ($verdict -eq "inaccurate") { "答案不完整或未命中资料" } else { "与资料一致，出处可核对" }
    Post-Json "/api/teach/review" @{ qaId = $s.qaId; verdict = $verdict; note = $note } $tea | Out-Null
    Write-Output ("抽检 " + $i + "：" + $s.question + " -> " + $verdict)
}

$m = (Get-Json "/api/teach/metrics?days=7" $tea).data
Write-Output ("指标：提问 " + $m.total + "，重复 " + $m.repeat + "，转人工 " + $m.handoff + "，差评 " + $m.bad +
    "，准确率 " + $m.accuracy + "%，满意度 " + $m.satisfaction + "%")

$report = (Get-Json "/api/teach/weekly-report?days=7" $tea).data
$dir = "D:\doubao\校园AI助教\docs\数据与评价"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$path = Join-Path $dir ("答疑周报-" + (Get-Date -Format "yyyy-MM-dd") + ".md")
[System.IO.File]::WriteAllText($path, $report.markdown, (New-Object System.Text.UTF8Encoding($false)))
Write-Output ("周报已写入：" + $path)
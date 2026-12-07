package com.school.rag.rag.impl;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 内置通用知识问答表（Mock 骨架的兜底能力）。
 * 当课程资料未召回相关片段时，先用这份内置词典回答常见计算机基础问题；
 * 真实大模型接入后，本类仅作为离线兜底，不再承担主要生成职责。
 */
@Component
public class MockKnowledgeBase {

    private static final List<Entry> ENTRIES = new ArrayList<>();

    private static void add(String answer, String... keywords) {
        ENTRIES.add(new Entry(List.of(keywords), answer));
    }

    static {
        add("进程是资源分配的最小单位，拥有独立地址空间；线程是 CPU 调度的最小单位，同一进程内的线程共享内存。进程切换开销大，线程切换开销小，线程间需要同步机制防止竞态。",
                "进程", "线程", "区别", "进程和线程");
        add("进程通常有就绪、运行、阻塞（等待）三种基本状态：就绪等待调度，运行占用 CPU，阻塞等待事件发生后回到就绪。",
                "进程状态", "就绪", "阻塞", "运行状态");
        add("死锁产生需要同时满足四个必要条件：互斥、占有且等待、不可剥夺、循环等待。破坏其中任一条件即可预防死锁。",
                "死锁", "必要条件", "循环等待");
        add("虚拟存储基于局部性原理，通过请求分页和页面置换，让程序在小于实际内存的空间中运行，逻辑上扩充了内存容量。常见置换算法有最佳置换、FIFO 和 LRU。",
                "虚拟存储", "虚拟内存", "页面置换", "局部性");
        add("TCP 面向连接、可靠，通过三次握手建立连接、序号确认与重传保证按序到达，用于文件传输等可靠场景；UDP 无连接、不可靠、开销小延迟低，适合直播、语音、实时游戏。",
                "tcp", "udp", "区别", "传输层");
        add("TCP 建立连接需要三次握手，释放连接需要四次挥手；握手用于同步序列号并确认双方收发能力，挥手保证数据传输完毕后再关闭。",
                "三次握手", "四次挥手", "握手", "挥手");
        add("HTTP 基于请求—响应模式，默认端口 80；HTTPS 在 HTTP 之上加入 TLS 加密，默认端口 443。状态码 2xx 成功、3xx 重定向、4xx 客户端错误、5xx 服务器错误。",
                "http", "https", "状态码", "端口");
        add("事务具备 ACID 特性：原子性（不可分割）、一致性（保持数据一致）、隔离性（并发互不干扰）、持久性（提交后永久保存）。",
                "事务", "acid", "原子性", "一致性", "隔离性", "持久性");
        add("索引是加快查找的数据结构（常见 B+ 树、哈希索引），能显著提升查询速度，但会占用空间并降低增删改的维护效率，应建在查询条件、连接、排序分组的列上。",
                "索引", "查找", "查询优化");
        add("快速排序平均时间复杂度 O(n log n)，最坏 O(n²)；归并排序稳定且为 O(n log n)；堆排序 O(n log n)；冒泡、选择、插入平均为 O(n²)。",
                "快速排序", "排序", "时间复杂度", "快排");
        add("二分查找要求数据有序，时间复杂度 O(log n)；顺序查找为 O(n)；哈希查找平均 O(1)。",
                "二分查找", "查找", "log n");
        add("面向对象三大特性是封装、继承、多态：封装隐藏内部实现，继承复用并扩展父类，多态指同一方法在不同对象上表现出不同行为。",
                "面向对象", "封装", "继承", "多态", "oop");
        add("编译型语言运行前一次性编译成机器码，执行效率高，如 C、C++；解释型语言由解释器逐行执行，灵活易跨平台，如 Python、JavaScript；Java 先编译为字节码再由虚拟机执行。",
                "编译", "解释", "编译型", "解释型", "java", "python");
        add("高速缓存（Cache）位于 CPU 与主存之间，利用局部性原理缓解二者速度差距，按层次分为寄存器、Cache、主存、外存，越靠近 CPU 越快、容量越小。",
                "cache", "缓存", "高速缓存", "存储器层次");
        add("栈是后进先出（LIFO）结构，用于函数调用、表达式求值和括号匹配；队列是先进先出（FIFO）结构，用于调度、广度优先搜索和消息缓冲。",
                "栈", "队列", "lifo", "fifo");
        add("二叉树遍历分为前序（根左右）、中序（左根右）、后序（左右根）和层序遍历；二叉搜索树左子树小于根、右子树大于根，平均查找接近 O(log n)。",
                "二叉树", "遍历", "前序", "中序", "后序");
        add("主键唯一标识一条记录，非空且不重复；外键引用另一张表的主键，用于维护表间关联，保证参照完整性。",
                "主键", "外键", "主码", "参照完整性");
        add("IP 地址在网络层标识主机，MAC 地址在数据链路层标识网卡；ARP 协议负责将 IP 地址解析为对应的 MAC 地址。",
                "ip地址", "mac", "arp", "网络层");
    }

    /** 在内置词典中匹配答案；未命中返回空。 */
    public Optional<String> answer(String question) {
        if (question == null || question.isBlank()) {
            return Optional.empty();
        }
        String q = question.toLowerCase();
        Entry best = null;
        int bestScore = 0;
        for (Entry e : ENTRIES) {
            int score = 0;
            for (String kw : e.keywords) {
                if (q.contains(kw.toLowerCase())) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return bestScore > 0 ? Optional.ofNullable(best.answer) : Optional.empty();
    }

    private static class Entry {
        final List<String> keywords;
        final String answer;

        Entry(List<String> keywords, String answer) {
            this.keywords = keywords;
            this.answer = answer;
        }
    }
}

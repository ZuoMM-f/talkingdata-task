# Vibe Coding 说明文档

> 本文档记录高校选课管理系统中 AI 生成代码与人工修改优化的划分及原因。

---

## 1. AI 生成代码

### 1.1 基础框架搭建

**描述**: 由 AI 初始生成的 Maven Multi-Module 项目结构

```
studentCourseSelection (父项目)
├── pom.xml (SpringBoot 3.2.5)
├── common/
│   └── pom.xml
├── sql/
│   └── pom.xml
└── web/
    └── pom.xml
```

**AI 生成理由**: 标准 Maven 多模块脚手架，版本和依赖配置符合常规实践

---

### 1.2 EnrollRecord 实体类

**文件**: `common/src/main/java/com/talkingdata/studentcourse/common/entity/EnrollRecord.java`

**AI 初始生成内容**: 基础字段、getter/setter、toString 格式

**人工修改优化**:
- 新增 `courseType` 字段（原题无此字段）
- 优化 `toString()` 返回课程类型信息

**修改原因**: 题目三要求按课程类型分类展示，需在实体中增加 courseType 字段

```java
// 人工新增字段
private String courseType;

// 人工新增构造器（支持4个参数）
public EnrollRecord(String studentId, String courseId, String courseName, String courseType) {
    this.studentId = studentId;
    this.courseId = courseId;
    this.courseName = courseName;
    this.courseType = courseType;
}
```

---

### 1.3 EnrollmentProcessor 工具类

**文件**: `common/src/main/java/com/talkingdata/studentcourse/common/util/EnrollmentProcessor.java`

**AI 初始生成内容**: `deduplicate()`、`sort()`、`deduplicateAndSort()` 基础实现

**人工修改优化**:
- 添加 `classifyByCourseType()` 分类方法（原实现无此功能）

**修改原因**: 题目三明确要求按课程类型（公共课/专业课/选修课）分类存储和展示

```java
// 人工新增方法
public static Map<String, List<EnrollRecord>> classifyByCourseType(List<EnrollRecord> records) {
    if (records == null || records.isEmpty()) {
        return new HashMap<>();
    }
    return records.stream()
            .collect(Collectors.groupingBy(
                    r -> r.getCourseType() != null ? r.getCourseType() : "选修课"
            ));
}
```

---

### 1.4 EnrollmentService 业务层

**文件**: `web/src/main/java/com/talkingdata/studentcourse/web/service/EnrollmentService.java`

**AI 初始生成内容**: CSV 解析、去重排序调用、基础检索

**人工修改优化**:
1. 添加性能统计日志（解析耗时、去重排序耗时、总耗时）
2. 优化检索方法，支持大小写不敏感匹配
3. 添加空数据保护逻辑

**修改原因**:
- 题目三性能要求：1000条以上记录检索/排序响应≤1秒，需添加计时日志监控
- 检索功能需兼容学生输入的大小写差异

```java
// 人工新增性能统计
log.info("=== CSV导入性能统计 ===");
log.info("解析记录数: {}, 去重后记录数: {}, 总耗时: {} ms",
         parsedCount, processed.size(), endTime - startTime);

// 人工优化检索（大小写不敏感）
String k = keyword.trim().toLowerCase();
result = enrollments.stream()
        .filter(r -> r.getStudentId().toLowerCase().contains(k)
                || r.getCourseId().toLowerCase().contains(k)
                || r.getCourseName().toLowerCase().contains(k)
                || (r.getCourseType() != null && r.getCourseType().toLowerCase().contains(k)))
        .collect(Collectors.toList());
```

---

### 1.5 EnrollmentController 控制器

**文件**: `web/src/main/java/com/talkingdata/studentcourse/web/controller/EnrollmentController.java`

**AI 生成内容**: 标准 Spring MVC Controller，3个端点（index、import、search）

**人工修改优化**: 无需修改，AI 生成符合分层要求

---

### 1.6 Thymeleaf 前端页面

**文件**: `web/src/main/resources/templates/enrollment.html`

**AI 初始生成内容**: CSV 文本框、数据表格、提交表单

**人工修改优化**:
1. 添加课程类型列展示
2. 添加分类展示区域（按公共课/专业课/选修课分组）
3. 添加检索结果提示信息显示

**修改原因**:
- 原页面缺少课程类型列，无法验证分类功能
- 题目三要求"可按课程类型分类展示"，需添加对应 UI
- 检索为空时需显示"无匹配选课记录"提示

```html
<!-- 人工新增分类展示区域 -->
<div class="section" th:if="${not #maps.isEmpty(classified)}">
    <h2>按课程类型分类</h2>
    <div th:each="entry : ${classified}">
        <h3 th:text="${entry.key} + ' (' + ${#lists.size(entry.value)} + ')'"></h3>
        <table>
            <tr th:each="e : ${entry.value}">
                <td th:text="${e.studentId}"></td>
                <td th:text="${e.courseId}"></td>
                <td th:text="${e.courseName}"></td>
            </tr>
        </table>
    </div>
</div>
```

---

### 1.7 数据库脚本

**文件**: `sql/src/main/resources/sql/schema.sql`

**AI 生成内容**: courses 和 enrollments 建表语句

**人工修改优化**:
1. 调整测试数据，确保专业课选课人数覆盖：<50、=50、>50 三种情况
2. 添加摄影技术课程（C000013）无人选修，用于测试 LEFT JOIN

**修改原因**: 题目二要求"选课人数超过50人的专业课"，需确保测试数据能验证此条件筛选

```sql
-- 人工调整测试数据（确保专业课人数分布合理）
-- 计算机网络（C000007）：48人（<50，验证不入选）
-- 数据库原理（C000009）：53人（>50，验证入选）
-- Java程序设计（C000005）：61人（>50，验证入选）
```

---

### 1.8 SQL 查询语句

**文件**: `sql/src/main/resources/sql/queries.sql`

**AI 生成内容**: 两道统计查询 SQL

**人工修改优化**: 无需修改，AI 生成正确

```sql
-- 题目1（AI生成，正确）
SELECT c.course_id, c.course_name, COUNT(e.student_id) AS enroll_count
FROM courses c LEFT JOIN enrollments e ON c.course_id = e.course_id
GROUP BY c.course_id, c.course_name ORDER BY enroll_count DESC;

-- 题目2（AI生成，正确）
SELECT c.course_id, c.course_name, COUNT(e.student_id) AS enroll_count
FROM courses c INNER JOIN enrollments e ON c.course_id = e.course_id
WHERE c.course_type = '专业课'
GROUP BY c.course_id, c.course_name HAVING COUNT(e.student_id) > 50
ORDER BY enroll_count ASC;
```

---

### 1.9 单元测试

**文件**:
- `web/src/test/java/.../EnrollmentServiceTest.java`
- `web/src/test/java/.../EnrollmentServiceUnitTest.java`

**AI 生成内容**: 覆盖 CSV 解析、去重、排序、检索、分类的测试用例

**人工修改优化**:
- 添加 `@BeforeEach` 清空数据，避免测试用例间相互影响
- 添加性能测试用例（500条导入、1000条检索）

**修改原因**:
- 多测试用例共享同一 Service 实例，需保证数据隔离
- 题目三有明确性能要求，需验证是否满足

```java
// 人工新增
@BeforeEach
void setUp() {
    enrollmentService.getAllEnrollments().clear();
}

// 人工新增性能测试
@Test
void testPerformance_BatchImport500Records() {
    // 验证500条导入在1秒内完成
}
```

---

## 2. 修改原因汇总

| 文件 | 修改内容 | 修改原因 |
|------|----------|----------|
| EnrollRecord.java | 新增 courseType 字段 | 题目三要求按课程类型分类 |
| EnrollmentProcessor.java | 新增 classifyByCourseType() | 题目三分类存储需求 |
| EnrollmentService.java | 添加性能统计日志 | 题目三性能要求（≤1秒） |
| EnrollmentService.java | 大小写不敏感检索 | 提升用户体验 |
| enrollment.html | 添加分类展示区域 | 题目三"按课程类型展示"需求 |
| schema.sql | 调整测试数据分布 | 题目二验证需求 |
| *Test.java | 添加 @BeforeEach、性能测试 | 数据隔离、性能验证 |

---

## 3. Vibe Coding 协作模式

```
AI 初始生成 ──→ 人工审查 ──→ 人工修改优化 ──→ 验证通过
    │              │                │
    ▼              ▼                ▼
 基础框架    发现功能缺失     针对性修改
 样板代码    与需求不符      适配业务场景
 标准实现    测试覆盖不足     补充测试用例
```

**核心原则**:
- AI 负责标准实现和样板代码
- 人工负责需求适配、功能补全、测试完善
- 所有修改都有明确理由，追溯可查
# 题目四：分析与设计 - 解决思路与逻辑

---

## 一、核心数据模型设计

### 1.1 现有表结构分析

根据题目二已知表结构：

| 表名 | 主键 | 关联关系 |
|------|------|----------|
| enrollments | (student_id, course_id) | 外键 → courses.course_id |
| courses | course_id | 被 enrollments 引用 |

### 1.2 补充表设计

#### 教师表（teachers）

**补充理由**：课程由教师授课，需要记录授课教师信息

| 字段 | 设计理由 |
|------|----------|
| teacher_id | 教师唯一标识（主键） |
| teacher_name | 教师姓名 |
| teacher_title | 职称（教授/副教授/讲师） |
| department | 所属院系 |
| email | 联系方式 |

#### 学生表（students）

**补充理由**：选课系统需要管理学生基本信息

| 字段 | 设计理由 |
|------|----------|
| student_id | 学生唯一标识（主键，与现有enrollments一致） |
| student_name | 学生姓名 |
| major | 所学专业 |
| grade | 年级 |
| class_name | 班级 |

#### 课程表（courses）- 补充字段

**补充理由**：完善课程管理信息

| 新增字段 | 设计理由 |
|----------|----------|
| teacher_id | 授课教师（外键 → teachers） |
| semester | 开课学期 |
|上课时间 | 课程时间安排 |
|上课地点 | 教室/实验室 |

#### 选课记录表（enrollments）- 补充字段

**补充理由**：记录选课状态和成绩

| 新增字段 | 设计理由 |
|----------|----------|
| enroll_time | 原字段，已有时序信息 |
| status | 选课状态（已选/已退/已完成） |
| grade | 成绩（选课结束后录入） |

### 1.3 ER图

```
┌─────────────┐       ┌─────────────────┐       ┌─────────────┐
│  teachers   │       │    courses      │       │  students   │
├─────────────┤       ├─────────────────┤       ├─────────────┤
│ teacher_id  │◄──┐   │ course_id (PK)  │       │ student_id  │
│ teacher_name│   │   │ course_name     │       │ student_name│
│ title       │   └───│ teacher_id (FK) │       │ major       │
│ department  │       │ course_type     │       │ grade       │
└─────────────┘       │ capacity        │       └──────┬──────┘
                      │ semester        │              │
                      └────────┬────────┘              │
                               │                       │
                               ▼                       │
                      ┌─────────────────┐              │
                      │  enrollments    │              │
                      ├─────────────────┤              │
                      │ student_id (FK)─┼──────────────┘
                      │ course_id (FK)──┼─────────────►courses.course_id
                      │ enroll_time     │
                      │ status          │
                      │ grade           │
                      └─────────────────┘
```

### 1.4 表间关联关系

| 关系 | 说明 |
|------|------|
| teachers → courses | 一对多：一个教师可以授课多门课程 |
| courses → enrollments | 一对多：一门课程可以被多名学生选修 |
| students → enrollments | 一对多：一个学生可以选修多门课程 |
| enrollments 是关联表 | 关联 students 和 courses，实现多对多关系 |

---

## 二、并发风险分析

### 2.1 选课高峰期核心并发问题

#### 问题场景

选课高峰期（通常在学期初），大量学生同时选课，核心风险：

**1. 库存超卖问题（课程容量超限）**
```
正常逻辑：SELECT capacity FROM courses WHERE course_id = ? AND capacity > 0
       → UPDATE courses SET capacity = capacity - 1
问题：两个事务同时读到 capacity = 1，都执行成功，导致 capacity = -1
```

**2. 重复选课问题**
```
正常逻辑：INSERT INTO enrollments (student_id, course_id) VALUES (?, ?)
问题：学生重复点击或并发请求，两个事务同时检查都通过，导致重复选课记录
```

**3. 悲观锁竞争**
```
高并发下使用悲观锁（如 SELECT ... FOR UPDATE）会导致事务等待、数据库连接耗尽
```

#### 核心矛盾

```
课程容量是有限资源 + 选课操作不是原子的 + 并发请求无法避免
→ 必须通过并发控制保证数据一致性
```

### 2.2 解决方案：乐观锁 + 预检机制

#### 解决思路

```
步骤1：预检阶段（非阻塞）
  - 先查询课程剩余容量
  - 如果已满，立即返回"选课失败，容量已满"

步骤2：乐观锁更新
  - 使用 UPDATE courses SET capacity = capacity - 1
    WHERE course_id = ? AND capacity > 0
  - 检查影响行数：如果为0，说明容量已满或其他事务已抢走

步骤3：记录选课（事务内）
  - 只有乐观锁更新成功，才插入 enrollments 记录
```

#### 逻辑流程

```
学生发起选课请求
      │
      ▼
┌─────────────────┐
│ 1. 检查容量     │ capacity > 0?
│    (乐观读)     │
└───────┬─────────┘
        │
   容量足够          容量已满
        │               │
        ▼               ▼
┌─────────────────┐  返回"容量已满"
│ 2. 乐观锁扣减   │  UPDATE ... WHERE
│    capacity - 1 │  capacity > 0
└───────┬─────────┘
        │
   更新成功        更新失败（并发抢走了）
        │               │
        ▼               ▼
┌─────────────────┐  返回"选课失败"
│ 3. 写入选课记录 │
│    enrollments   │
└───────┬─────────┘
        │
        ▼
  返回"选课成功"
```

#### 关键SQL逻辑

```sql
-- 乐观锁扣减容量（原子操作）
UPDATE courses
SET capacity = capacity - 1
WHERE course_id = #{courseId}
  AND capacity > 0
  AND capacity - 1 >= 0;

-- 检查是否扣减成功（影响行数为0则失败）
-- 然后再插入 enrollments 记录
```

#### 为什么这个方案可行

| 特性 | 说明 |
|------|------|
| 非阻塞 | 预检阶段不锁表，高并发下不会排队等待 |
| 数据一致 | 乐观锁保证不会超卖 |
| 简单易实现 | 不需要分布式锁、消息队列等复杂组件 |
| 失败可重试 | 学生看到"容量已满"可以尝试其他课程 |

---

## 三、索引设计

### 3.1 设计原则

```
1. 针对查询频率高的字段建立索引
2. 考虑字段区分度（区分度低的字段不适合建索引）
3. 避免过多索引（影响写操作性能）
4. 遵循最左前缀原则（复合索引）
```

### 3.2 选课记录表（enrollments）索引设计

#### 分析查询场景

| 查询场景 | SQL示例 |
|----------|---------|
| 查某学生的所有选课 | `SELECT * FROM enrollments WHERE student_id = ?` |
| 查某课程的选课学生 | `SELECT * FROM enrollments WHERE course_id = ?` |
| 查某学生的某课程选课记录 | `SELECT * FROM enrollments WHERE student_id = ? AND course_id = ?` |
| 统计每门课程选课人数 | `SELECT course_id, COUNT(*) FROM enrollments GROUP BY course_id` |

#### 索引设计

| 索引名 | 索引字段 | 索引类型 | 设计理由 |
|--------|----------|----------|----------|
| idx_enrollments_student | student_id | B-Tree | 高频查询学生选课记录 |
| idx_enrollments_course | course_id | B-Tree | 高频查询课程选课情况 |
| uk_enrollments_student_course | (student_id, course_id) | Unique | 主键约束，同时满足复合查询 |

**理由说明**：
- **student_id 单列索引**：学生查询自己选课记录是高频操作
- **course_id 单列索引**：课程查询选课情况也是高频操作
- **复合唯一索引**：不仅约束主键，还支持 `student_id + course_id` 的组合查询

#### SQL

```sql
-- 选课记录表索引
CREATE INDEX idx_enrollments_student ON enrollments(student_id);
CREATE INDEX idx_enrollments_course ON enrollments(course_id);
-- 注意：主键本身已经是 (student_id, course_id)，无需额外创建复合索引
```

### 3.3 课程表（courses）索引设计

#### 分析查询场景

| 查询场景 | SQL示例 |
|----------|---------|
| 按课程类型查询 | `SELECT * FROM courses WHERE course_type = ?` |
| 按课程ID查询 | `SELECT * FROM courses WHERE course_id = ?` |
| 统计各类型课程数量 | `SELECT course_type, COUNT(*) FROM courses GROUP BY course_type` |
| 模糊搜索课程名称 | `SELECT * FROM courses WHERE course_name LIKE '%Java%'` |

#### 索引设计

| 索引名 | 索引字段 | 索引类型 | 设计理由 |
|--------|----------|----------|----------|
| pk_courses | course_id | Primary Key | 主键自带的聚簇索引 |
| idx_courses_type | course_type | B-Tree | 支持按课程类型筛选 |
| idx_courses_name | course_name | B-Tree | 支持课程名称模糊搜索 |

**理由说明**：
- **course_id 主键**：已是聚簇索引，无需额外索引
- **course_type 索引**：课程类型枚举值有限（公共课/专业课/选修课），但查询频率高，适合建索引
- **course_name 索引**：课程名称搜索是常见需求，但注意前缀模糊匹配无法利用索引

#### SQL

```sql
-- 课程表索引
CREATE INDEX idx_courses_type ON courses(course_type);
-- course_name 的模糊搜索如果是 '%xxx%' 则无法用索引
-- 如果是 'xxx%' 可以用索引，但 '%xxx%' 需要全文索引或搜索引擎
```

### 3.4 索引设计总结

| 表名 | 索引 | 类型 | 用途 |
|------|------|------|------|
| enrollments | student_id | B-Tree | 按学生查选课 |
| enrollments | course_id | B-Tree | 按课程查选课 |
| courses | course_type | B-Tree | 按类型筛选课程 |
| courses | course_name | B-Tree | 课程名称搜索（限前缀匹配） |

**注意**：不要在 enrollments 上建太多索引，因为选课操作是高频写入，索引会影响插入性能。

---

## 四、设计总结

| 设计点 | 核心思路 |
|--------|----------|
| 数据模型 | 教师表完善课程归属，学生表管理学生信息，ER图展示关联关系 |
| 并发控制 | 乐观锁 + 预检机制，避免库存超卖，不阻塞其他学生 |
| 索引设计 | 针对高频查询字段建立索引，平衡读性能和写性能 |
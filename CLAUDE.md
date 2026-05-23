# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 项目概述

高校选课管理系统 - 学生选课基础处理工具。核心功能包括选课记录的、去重、排序、分类存储和检索。

## Maven Multi-Module 项目结构

```
studentCourseSelection (父项目, SpringBoot 3.2.5)
├── pom.xml (统一版本管理)
├── common (公共模块)
│   └── src/main/java/com/talkingdata/studentcourse/common/
│       ├── entity/EnrollRecord.java
│       └── util/EnrollmentProcessor.java (去重+排序+分类)
├── sql (SQL题目模块)
│   └── src/main/resources/sql/queries.sql
└── web (SpringBoot主应用)
    ├── pom.xml (依赖 common)
    └── src/main/
        ├── java/com/talkingdata/studentcourse/web/
        │   ├── WebApplication.java
        │   ├── controller/EnrollmentController.java
        │   └── service/EnrollmentService.java
        └── resources/
            ├── application.yml
            └── templates/enrollment.html
```

## 构建与运行

```bash
# 构建项目
mvn clean install

# 运行 web 模块
cd web && mvn spring-boot:run

# 访问 http://localhost:8080/enrollment
```

## 架构要求

严格遵循分层设计：**Controller → Service → 实体层**
- 业务逻辑必须写在 Service 层，禁止写在 Controller 中
- 前端页面简洁，无需复杂框架

## 核心数据模型

### EnrollRecord（选课记录）
| 字段 | 格式 | 说明 |
|------|------|------|
| studentId | S+6位数字 | 学生ID |
| courseId | C+6位数字 | 课程ID |
| courseName | String | 课程名称 |

### 数据库表
- **enrollments**: student_id, course_id, enroll_time
- **courses**: course_id, course_name, course_type (公共课/专业课), capacity

## 功能需求

### 后端核心功能
1. **去重**: 学生ID + 课程ID 完全一致视为重复记录，直接移除
2. **排序**: 先按学生ID升序，相同时按课程ID升序
3. **分类存储**: 按课程类型（公共课/专业课/选修课）分类存储，支持手动标注或自动识别
4. **检索功能**: 支持按学生ID、课程ID、课程名称、课程类型四种关键词检索，检索不到提示"无匹配选课记录"

### 性能要求
- 1000条以上记录检索/排序响应 ≤1秒
- 支持单次 ≥500条批量导入

## 前端需求

### 页面功能
1. **数据批量导入**: 文本框输入CSV格式数据（格式：`S000001,C000001,Java程序设计,专业课`），点击导入按钮提交
2. **数据展示**: 展示经后端处理后的选课数据，按课程类型分类展示

## SQL统计需求

1. 统计每门课程的选课人数（课程ID、课程名称、enroll_count），按选课人数降序
2. 统计选课人数超过50人的专业课（课程ID、课程名称、选课人数），按选课人数升序

## 并发与索引

- 选课高峰期存在并发问题，需考虑并发控制方案
- 针对 enrollments 表和 courses 表需设计合理索引
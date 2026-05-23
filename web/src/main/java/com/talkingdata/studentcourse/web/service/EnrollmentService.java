package com.talkingdata.studentcourse.web.service;

import com.talkingdata.studentcourse.common.entity.EnrollRecord;
import com.talkingdata.studentcourse.common.util.EnrollmentProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class EnrollmentService {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentService.class);

    private final List<EnrollRecord> enrollments = new ArrayList<>();

    public List<EnrollRecord> processCSVData(String csvData) {
        long startTime = System.currentTimeMillis();

        List<EnrollRecord> records = parseCSV(csvData);
        int parsedCount = records.size();

        long sortStartTime = System.currentTimeMillis();
        List<EnrollRecord> processed = EnrollmentProcessor.deduplicateAndSort(records);
        long sortEndTime = System.currentTimeMillis();

        enrollments.clear();
        enrollments.addAll(processed);

        long endTime = System.currentTimeMillis();
        long totalTime = endTime - startTime;
        long sortTime = sortEndTime - sortStartTime;

        log.info("=== CSV导入性能统计 ===");
        log.info("解析记录数: {}", parsedCount);
        log.info("去重后记录数: {}", processed.size());
        log.info("去重去除记录数: {}", parsedCount - processed.size());
        log.info("解析耗时: {} ms", totalTime - sortTime);
        log.info("去重排序耗时: {} ms", sortTime);
        log.info("总耗时: {} ms", totalTime);

        return processed;
    }

    public List<EnrollRecord> search(String keyword) {
        long startTime = System.currentTimeMillis();

        List<EnrollRecord> result;
        if (keyword == null || keyword.trim().isEmpty()) {
            result = enrollments;
        } else {
            String k = keyword.trim().toLowerCase();
            result = enrollments.stream()
                    .filter(r -> r.getStudentId().toLowerCase().contains(k)
                            || r.getCourseId().toLowerCase().contains(k)
                            || r.getCourseName().toLowerCase().contains(k)
                            || (r.getCourseType() != null && r.getCourseType().toLowerCase().contains(k)))
                    .collect(Collectors.toList());
        }

        long endTime = System.currentTimeMillis();
        log.info("=== 检索性能统计 ===");
        log.info("检索关键词: {}", keyword);
        log.info("总记录数: {}", enrollments.size());
        log.info("匹配记录数: {}", result.size());
        log.info("检索耗时: {} ms", endTime - startTime);

        return result;
    }

    private List<EnrollRecord> parseCSV(String csvData) {
        List<EnrollRecord> records = new ArrayList<>();
        String[] lines = csvData.split("\n");
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split(",");
            if (parts.length >= 3) {
                String studentId = parts[0].trim();
                String courseId = parts[1].trim();
                String courseName = parts[2].trim();
                String courseType = parts.length > 3 ? parts[3].trim() : "选修课";
                records.add(new EnrollRecord(studentId, courseId, courseName, courseType));
            }
        }
        return records;
    }

    public Map<String, List<EnrollRecord>> getClassifiedEnrollments() {
        return EnrollmentProcessor.classifyByCourseType(enrollments);
    }

    public List<EnrollRecord> getAllEnrollments() {
        return enrollments;
    }
}
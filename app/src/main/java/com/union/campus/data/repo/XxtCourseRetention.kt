package com.union.campus.data.repo

import com.union.campus.domain.XxtHomework

/** 成功课程（包括成功空列表）完全替换；仅失败课程沿用旧内容。 */
internal fun retainFailedCourseHomework(
    fresh: List<XxtHomework>,
    previous: List<XxtHomework>,
    failedCourses: Set<Pair<String, String>>,
): List<XxtHomework> = (fresh + previous.filter { (it.courseId to it.clazzId) in failedCourses })
    .distinctBy { it.key }

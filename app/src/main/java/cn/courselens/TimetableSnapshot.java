package cn.courselens;

/** Editable timetable inputs captured before a school refresh or assistant request. */
record TimetableSnapshot(String id, String courses, String term, String adjustments, String times) {
    int lostAdjustments(String editedCourses) {
        var before = Course.parse(courses);
        var after = Course.parse(editedCourses);
        int lost = 0;
        for (CourseAdjustment change : CourseAdjustment.parse(adjustments)) {
            if (change.applies(before, term) && !change.applies(after, term)) lost++;
        }
        return lost;
    }
}

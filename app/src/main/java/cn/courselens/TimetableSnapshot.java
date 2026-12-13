package cn.courselens;

import java.util.Map;
import java.util.Objects;

/** Editable timetable inputs captured before a school refresh or assistant request. */
record TimetableSnapshot(String id, String courses, String term, String adjustments, String times) {
    static final String DEFAULT_TERM = "2026-08-31";

    // A retry can start from an already stale page even when nothing changes during this request.
    boolean matchesStored(Map<String, ?> stored) {
        if (!courses.equals(Objects.toString(stored.get("courses"), ""))
                || !term.equals(Objects.toString(stored.get("term"), DEFAULT_TERM))
                || !adjustments.equals(Objects.toString(stored.get("courseAdjustments"), ""))) return false;
        String savedTimes = Objects.toString(stored.get("classTimes"), "");
        if (times.equals(savedTimes)) return true;
        try {
            return times.equals(ClassTimes.parse(savedTimes).encode());
        } catch (IllegalArgumentException | java.time.DateTimeException invalid) {
            return false;
        }
    }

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

package cn.courselens;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Week-relative placement in class-period units. Pixel sizes and views belong to the screen. */
final class TimetableWeek {
    static final class Card {
        final ExamRecords.Exam exam;
        final int day;
        final float top, height;

        Card(ExamRecords.Exam exam, int day, TimetableAxis.Exam interval, TimetableAxis axis) {
            this.exam = exam;
            this.day = day;
            top = axis.y(interval.start);
            height = Math.max(1f, axis.y(interval.end) - top);
        }
    }

    final TimetableAxis axis;
    final List<Card> cards;
    final boolean hasExams;

    TimetableWeek(LocalDate firstDay, ClassTimes times, ExamRecords records) {
        List<TimetableAxis.Exam> intervals = new ArrayList<>();
        List<ExamRecords.Exam> timed = new ArrayList<>();
        boolean any = false;
        for (int day = 0; day < 7; day++) {
            for (ExamRecords.Exam exam : records.on(firstDay.plusDays(day))) {
                any = true;
                if (exam.time.isEmpty()) continue;
                timed.add(exam);
                intervals.add(new TimetableAxis.Exam(exam.time, exam.endTime));
            }
        }
        hasExams = any;
        axis = new TimetableAxis(times.starts, times.ends, intervals);
        List<Card> placed = new ArrayList<>();
        for (int i = 0; i < timed.size(); i++) {
            ExamRecords.Exam exam = timed.get(i);
            int column = (int) (exam.date.toEpochDay() - firstDay.toEpochDay());
            placed.add(new Card(exam, column, intervals.get(i), axis));
        }
        cards = Collections.unmodifiableList(placed);
    }
}

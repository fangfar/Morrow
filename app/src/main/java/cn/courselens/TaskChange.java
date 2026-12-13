package cn.courselens;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import cn.courselens.ChaoxingClient.Result;
import cn.courselens.ChaoxingClient.Work;

/** A task edit is checked again against the latest cache on the save worker. */
final class TaskChange implements Consumer<Result> {
    private enum Action { EDIT, COMPLETE, REOPEN, DELETE, RESTORE }

    static final class Stale extends IllegalStateException {
        Stale() { super("任务已变化，请重新打开后核对。"); }
    }

    record Fields(String title, String course, String deadline) {
        private static final DateTimeFormatter FORMAT =
                DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

        static Fields checked(String title, String course, String deadline, String previousDeadline) {
            String name = title.trim(), group = course.trim(), time = deadline.trim();
            if (name.isEmpty() || name.length() > 200) throw new IllegalArgumentException("请输入 1–200 个字的任务名称");
            if (group.length() > 100) throw new IllegalArgumentException("分类最多 100 个字");
            if (time.isEmpty()) time = "截止时间未知";
            if (!time.equals(previousDeadline) && !time.equals("截止时间未知") && !time.equals("未提供截止时间")) {
                LocalDateTime.parse(time, FORMAT);
            }
            return new Fields(name, group.isEmpty() ? "手动任务" : group, time);
        }
    }

    private final Action action;
    private final Work expected;
    private final Fields fields;

    private TaskChange(Action action, Work expected, Fields fields) {
        this.action = action;
        this.expected = expected == null ? null : ChaoxingCache.copy(expected);
        this.fields = fields;
    }

    static TaskChange edit(Work work, Fields fields) { return new TaskChange(Action.EDIT, work, fields); }
    static TaskChange delete(Work work) { return new TaskChange(Action.DELETE, work, null); }
    static TaskChange restore(Work work) { return new TaskChange(Action.RESTORE, work, null); }
    static TaskChange complete(Work work) { return new TaskChange(Action.COMPLETE, work, null); }
    static TaskChange reopen(Work work) { return new TaskChange(Action.REOPEN, work, null); }

    boolean local() { return expected == null || expected.local(); }

    private Work current(Result data) {
        boolean restoring = action == Action.RESTORE;
        Work row = ChaoxingCache.find(restoring ? data.deleted : data.items, expected);
        if (row == null || !row.workKey.equals(expected.workKey) || !row.courseKey.equals(expected.courseKey)
                || !row.course.equals(expected.course) || !row.title.equals(expected.title)
                || !row.deadline.equals(expected.deadline) || !row.status.equals(expected.status)
                || !row.originalTitle.equals(expected.originalTitle) || row.deletedAt != expected.deletedAt
                || row.edited != expected.edited || row.deadlineEdited != expected.deadlineEdited) throw new Stale();
        if (!restoring && !row.local() && action != Action.REOPEN && !ChaoxingCache.visible(data, row)) throw new Stale();
        return row;
    }

    @Override public void accept(Result data) {
        if (expected == null) {
            Work added = new Work(fields.course(), fields.title(), "未完成", "");
            added.workKey = "local:" + UUID.randomUUID();
            added.courseKey = "local";
            added.deadline = fields.deadline();
            data.items.add(added);
            return;
        }
        Work row = current(data);
        if (action == Action.RESTORE) {
            if (ChaoxingCache.find(data.items, row) != null) throw new Stale();
            data.deleted.remove(row);
            row.deletedAt = 0;
            data.items.add(row);
            return;
        }
        if (action == Action.DELETE) {
            if (ChaoxingCache.find(data.deleted, row) != null) throw new Stale();
            data.items.remove(row);
            row.deletedAt = System.currentTimeMillis();
            data.deleted.add(row);
            return;
        }
        String status = switch (action) {
            case COMPLETE -> "已完成";
            case REOPEN -> "未完成";
            default -> row.status;
        };
        Fields next = fields == null ? new Fields(row.title, row.course, row.deadline) : fields;
        Work changed = new Work(next.course(), next.title(), status, row.url);
        changed.workKey = row.workKey;
        changed.courseKey = row.courseKey;
        changed.edited = !row.local();
        changed.originalTitle = row.originalTitle.isEmpty() && !row.local() ? row.title : row.originalTitle;
        changed.deadline = next.deadline();
        changed.deadlineEdited = row.deadlineEdited || !changed.deadline.equals(row.deadline)
                && !(changed.deadline.equals("截止时间未知") && row.deadline.equals("未提供截止时间"));
        data.items.set(data.items.indexOf(row), changed);
    }
}

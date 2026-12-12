package cn.courselens;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.courselens.ChaoxingClient.Result;
import cn.courselens.ChaoxingClient.Work;
import cn.courselens.TaskDeadline.Entry;

/** Prepared from the two published cache snapshots, without touching any views. */
record TaskList(Map<String, List<Entry>> groups, Entry nearest) {
    static final int PAGE_SIZE = 48;

    record Page(int index, int count, Map<String, List<Entry>> groups, Entry nearest) {}

    // Slice the already grouped order. A large course can continue on the next page.
    Page page(int requested) {
        int size = 0;
        for (var group : groups.values()) size += group.size();
        int count = Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE);
        int index = Math.max(0, Math.min(requested, count - 1));
        if (count == 1) return new Page(0, 1, groups, nearest);
        int skip = index * PAGE_SIZE, left = PAGE_SIZE;
        Map<String, List<Entry>> visible = new LinkedHashMap<>();
        for (var group : groups.entrySet()) {
            List<Entry> rows = group.getValue();
            if (skip >= rows.size()) {
                skip -= rows.size();
                continue;
            }
            int take = Math.min(left, rows.size() - skip);
            visible.put(group.getKey(), new ArrayList<>(rows.subList(skip, skip + take)));
            left -= take;
            if (left == 0) break;
            skip = 0;
        }
        return new Page(index, count, visible, index == 0 ? nearest : null);
    }

    static TaskList prepare(Result local, Result platform, LocalDateTime now) {
        List<Work> pending = new ArrayList<>();
        for (Work work : local.items) if (!work.completed()) pending.add(work);
        if (platform != null) {
            var visible = ChaoxingCache.visibility(platform);
            for (Work work : platform.items) {
                if (!work.completed() && (work.local() || visible.test(work))) {
                    pending.add(work);
                }
            }
        }
        Map<String, List<Entry>> groups = new LinkedHashMap<>();
        Entry nearest = null;
        for (Entry entry : TaskDeadline.sorted(pending, now)) {
            if (nearest == null && entry.timing().known()) nearest = entry;
            groups.computeIfAbsent(entry.work().course, name -> new ArrayList<>()).add(entry);
        }
        return new TaskList(groups, nearest);
    }
}

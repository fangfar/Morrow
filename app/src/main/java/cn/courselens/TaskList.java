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

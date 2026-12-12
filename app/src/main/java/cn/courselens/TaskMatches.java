package cn.courselens;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.courselens.ChaoxingClient.Work;

/** A duplicate identity must never silently select the first or last task. */
final class TaskMatches {
    private static final Work AMBIGUOUS = new Work("", "", "", "");
    private final Map<String, Work> keys = new HashMap<>();
    private final Map<String, Work> titles = new HashMap<>();

    private static String original(Work work) {
        return work.originalTitle.isEmpty() ? work.title : work.originalTitle;
    }

    private void add(Work work) {
        if (!work.workKey.isEmpty()) addKey(work);
        titles.merge(original(work), work, (a, b) -> AMBIGUOUS);
    }

    private void addKey(Work work) {
        keys.merge(work.workKey, work, (a, b) -> AMBIGUOUS);
    }

    private static Work unique(Work a, Work b) {
        return a == null ? b : b == null ? a : AMBIGUOUS;
    }

    private Work lookup(String key, String title, TaskMatches legacy) {
        if (!key.isEmpty()) {
            Work match = unique(keys.get(key), legacy == null ? null : legacy.keys.get(key));
            if (match != null) return match == AMBIGUOUS ? null : match;
        }
        if (title == null) return null;
        Work match = unique(titles.get(title), legacy == null ? null : legacy.titles.get(title));
        return fallback(key, match);
    }

    private static Work fallback(String key, Work match) {
        if (match == null || match == AMBIGUOUS) return null;
        return key.isEmpty() || match.workKey.isEmpty() ? match : null;
    }

    /** Within one course, title fallback requires uniqueness on both sides. */
    static final class Course {
        private final TaskMatches old = new TaskMatches();
        private final Map<String, Integer> incoming = new HashMap<>();

        Course(List<Work> previous, List<Work> fresh) {
            for (Work row : previous) old.add(row);
            for (Work row : fresh) incoming.merge(row.title, 1, Integer::sum);
        }

        Work previous(Work row) {
            return old.lookup(row.workKey, incoming.get(row.title) == 1 ? row.title : null, null);
        }

        boolean deleted(Work row) {
            Work removed = previous(row);
            if (removed == null) return false;
            if (removed.workKey.isEmpty() && !row.workKey.isEmpty()) {
                removed.workKey = row.workKey;
                old.addKey(removed);
            }
            return true;
        }
    }

    /** Refresh counters use the same cross-version course matching as a single edit. */
    static final class History {
        private final Map<String, TaskMatches> keyed = new HashMap<>();
        private final Map<String, TaskMatches> legacy = new HashMap<>();
        private final Map<String, TaskMatches> named = new HashMap<>();
        private final TaskMatches empty = new TaskMatches();

        History(List<Work> rows) {
            for (Work row : rows) {
                if (row.courseKey.isEmpty()) legacy.computeIfAbsent(row.course, k -> new TaskMatches()).add(row);
                else keyed.computeIfAbsent(row.courseKey, k -> new TaskMatches()).add(row);
                named.computeIfAbsent(row.course, k -> new TaskMatches()).add(row);
            }
        }

        Work find(Work target) {
            if (target.courseKey.isEmpty()) {
                return named.getOrDefault(target.course, empty).lookup(target.workKey, original(target), null);
            }
            return keyed.getOrDefault(target.courseKey, empty)
                    .lookup(target.workKey, original(target), legacy.get(target.course));
        }
    }

    static Work find(List<Work> rows, Work target) {
        Work byId = null, byTitle = null;
        String title = original(target);
        for (Work row : rows) {
            boolean byKey = !target.courseKey.isEmpty() && !row.courseKey.isEmpty();
            if (byKey ? !target.courseKey.equals(row.courseKey) : !target.course.equals(row.course)) continue;
            if (!target.workKey.isEmpty() && target.workKey.equals(row.workKey)) byId = unique(byId, row);
            if (title.equals(original(row))) byTitle = unique(byTitle, row);
        }
        if (byId != null) return byId == AMBIGUOUS ? null : byId;
        return fallback(target.workKey, byTitle);
    }
}

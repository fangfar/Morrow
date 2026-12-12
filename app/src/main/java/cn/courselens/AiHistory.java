package cn.courselens;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.BiConsumer;
import org.json.JSONArray;
import org.json.JSONObject;

/** Keep the live reply attached while the reader browses one older window. */
final class AiHistory {
    static final int WINDOW = 32;
    final LinearLayout live;
    private final LinearLayout archive;
    private final ScrollView scroll;
    private final SecondaryUi ui;
    private final JSONArray messages;
    private final BiConsumer<LinearLayout, JSONObject> bind;
    private int first;

    AiHistory(LinearLayout body, ScrollView scroll, SecondaryUi ui, JSONArray messages,
              BiConsumer<LinearLayout, JSONObject> bind) {
        this.scroll = scroll;
        this.ui = ui;
        this.messages = messages;
        this.bind = bind;
        archive = column(body, "ai-archive");
        archive.setVisibility(View.GONE);
        live = column(body, "ai-history");
        renderLatest(WINDOW);
        if (first > 0) bottom();
    }

    private static LinearLayout column(LinearLayout body, String tag) {
        LinearLayout column = new LinearLayout(body.getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        column.setTag(tag);
        body.addView(column, new LinearLayout.LayoutParams(-1, -2));
        return column;
    }

    private void link(LinearLayout parent, String tag, String label, Runnable action) {
        TextView text = ui.text(label, 14, ui.PRIMARY);
        text.setMinHeight(ui.dp(48));
        text.setGravity(Gravity.CENTER);
        text.setTag(tag);
        text.setFocusable(true);
        text.setOnClickListener(v -> action.run());
        ui.focusOutline(text);
        parent.addView(text, new LinearLayout.LayoutParams(-1, -2));
    }

    private void renderLatest(int limit) {
        first = Math.max(0, messages.length() - limit);
        if (first > 0) link(live, "ai-older", "查看更早的消息", () -> browse(first));
        render(live, first, messages.length());
    }

    private void render(LinearLayout parent, int start, int end) {
        for (int i = start; i < end; i++) {
            JSONObject entry = messages.optJSONObject(i);
            if (entry != null) bind.accept(parent, entry);
        }
    }

    private void browse(int end) {
        int start = Math.max(0, end - WINDOW);
        live.setVisibility(View.GONE);
        archive.removeAllViews();
        archive.setVisibility(View.VISIBLE);
        if (start > 0) link(archive, "ai-earlier", "查看更早的消息", () -> browse(start));
        link(archive, "ai-latest", "回到最新消息", this::latest);
        render(archive, start, end);
        if (end < first) link(archive, "ai-newer", "查看较新的消息", () -> browse(end + WINDOW));
        else link(archive, "ai-return", "回到最新消息", this::latest);
        scroll.scrollTo(0, 0);
    }

    private void latest() {
        archive.removeAllViews();
        archive.setVisibility(View.GONE);
        live.setVisibility(View.VISIBLE);
        bottom();
    }

    private void bottom() {
        scroll.post(() -> {
            if (live.getVisibility() == View.VISIBLE) scroll.fullScroll(View.FOCUS_DOWN);
        });
    }

    void followReply() {
        if (live.getVisibility() != View.VISIBLE) return;
        View content = scroll.getChildAt(0);
        if (content != null && content.getHeight() - scroll.getHeight() - scroll.getScrollY() < ui.dp(160)) bottom();
    }

    void beforeSend() {
        if (archive.getVisibility() == View.VISIBLE) latest();
        // Leave room for several turns so a long session does not rebuild on every keystroke or turn.
        if (messages.length() - first > WINDOW - 2) {
            live.removeAllViews();
            renderLatest(WINDOW / 2);
        }
    }
}

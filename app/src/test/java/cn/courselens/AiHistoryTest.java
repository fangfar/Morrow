package cn.courselens;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.util.ReflectionHelpers.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AiHistoryTest {
    private static JSONArray messages(int count) throws Exception {
        JSONArray result = new JSONArray();
        for (int i = 0; i < count; i++) {
            result.put(new JSONObject().put("role", i % 2 == 0 ? "user" : "assistant")
                    .put("content", "消息" + i));
        }
        return result;
    }

    private static ArrayList<String> lines(LinearLayout group) {
        ArrayList<String> values = new ArrayList<>();
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if ("ai-user-message".equals(child.getTag()) || "ai-assistant-message".equals(child.getTag())) {
                values.add(((TextView) child).getText().toString());
            }
        }
        return values;
    }

    @Test public void browsingEveryWindowPreservesTheLiveReplyDraftAndFullHistory() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            AiChats store = callInstanceMethod(activity, "aiStore");
            var source = messages(73);
            source.getJSONObject(9).put("attachments", new JSONArray().put(new JSONObject().put("name", "练习.pdf")));
            store.messages(source);
            callInstanceMethod(activity, "aiAssistant");
            View page = getField(activity, "aiPage");
            LinearLayout live = page.findViewWithTag("ai-history");
            LinearLayout archive = page.findViewWithTag("ai-archive");
            assertEquals(32, lines(live).size());
            assertEquals("消息41", lines(live).get(0));
            TextView streaming = live.findViewWithTag("ai-assistant-message");
            EditText editor = page.findViewWithTag("ai-message");
            editor.setText("一段草稿");
            editor.setSelection(1, 3);
            live.findViewWithTag("ai-older").performClick();
            assertEquals(View.GONE, live.getVisibility());
            assertEquals("消息9\n[附件：练习.pdf]", lines(archive).get(0));
            assertEquals("消息40", lines(archive).get(31));
            streaming.setText("生成中的回复");
            archive.findViewWithTag("ai-earlier").performClick();
            assertEquals(9, lines(archive).size());
            assertEquals("消息0", lines(archive).get(0));
            assertNull(archive.findViewWithTag("ai-earlier"));
            archive.findViewWithTag("ai-newer").performClick();
            assertEquals(32, lines(archive).size());
            archive.findViewWithTag("ai-latest").performClick();
            assertEquals(0, archive.getChildCount());
            assertSame(streaming, live.findViewWithTag("ai-assistant-message"));
            assertEquals("生成中的回复", streaming.getText().toString());
            assertEquals("一段草稿", editor.getText().toString());
            assertEquals(1, editor.getSelectionStart());
            assertEquals(3, editor.getSelectionEnd());
            assertEquals(source.toString(), new AiChats(activity).chat().getJSONArray("messages").toString());
            assertEquals(73, ((JSONArray) getField(activity, "aiChat")).length());
        }
    }

    @Test public void longSessionReleasesOldViewsAndSendsFromTheLatestWindow() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            var source = messages(32);
            LinearLayout body = new LinearLayout(activity);
            var timeline = new AiHistory(body, new ScrollView(activity), new SecondaryUi(activity), source,
                    (parent, entry) -> parent.addView(new TextView(activity)));
            assertNull(body.findViewWithTag("ai-older"));
            for (int i = 0; i < 100; i++) {
                if (i == 1) body.findViewWithTag("ai-older").performClick();
                timeline.beforeSend();
                assertEquals(View.VISIBLE, timeline.live.getVisibility());
                for (int j = 0; j < 2; j++) {
                    source.put(new JSONObject().put("content", "追加消息"));
                    timeline.live.addView(new TextView(activity));
                }
                assertTrue(timeline.live.getChildCount() <= 33);
                assertEquals(0, ((LinearLayout) body.findViewWithTag("ai-archive")).getChildCount());
            }
            assertEquals(232, source.length());
        }
    }

    @Test public void oversizedReasoningStillSavesTheVisibleReplyExactlyOnce() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            callInstanceMethod(activity, "aiAssistant");
            callInstanceMethod(activity, "rememberAiResponse", ClassParameter.from(AiTurn.Reply.class,
                    new AiTurn.Reply("答复", "x".repeat(4_000_001), null)));
            JSONArray messages = new AiChats(activity).chat().getJSONArray("messages");
            assertEquals(1, messages.length());
            assertEquals("答复", messages.getJSONObject(0).getString("content"));
            assertFalse(messages.getJSONObject(0).has("reasoning_content"));
            assertFalse(((JSONArray) getField(activity, "aiChat")).getJSONObject(0).has("reasoning_content"));
        }
    }

    @Test public void chatReplacementReleasesPickerAndPendingPermissionPages() throws Exception {
        try (var controller = Robolectric.buildActivity(MainActivity.class).setup()) {
            MainActivity activity = controller.get();
            callInstanceMethod(activity, "aiAssistant");
            View page = getField(activity, "aiPage");
            setField(activity, "aiAttachmentPage", page);
            setField(activity, "aiPendingPhonePage", page);
            setField(activity, "aiPendingPhoneQuestion", "原问题");
            callInstanceMethod(activity, "aiTemporaryChat");
            assertNotSame(page, getField(activity, "aiPage"));
            assertNull(getField(activity, "aiAttachmentPage"));
            assertNull(getField(activity, "aiPendingPhonePage"));
            assertNull(getField(activity, "aiPendingPhoneQuestion"));
        }
    }
}

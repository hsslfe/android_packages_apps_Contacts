/* SPDX-License-Identifier: Apache-2.0 */
package com.android.contacts.quickcontact;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.CancellationSignal;
import android.provider.CallLog.Calls;
import android.telephony.PhoneNumberUtils;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import com.android.contacts.R;
import com.android.contacts.model.Contact;
import com.android.contacts.model.RawContact;
import com.android.contacts.model.dataitem.DataItem;
import com.android.contacts.model.dataitem.PhoneDataItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Read-only, contact-specific platform call history. Never queries third-party app logs. */
public final class ContactCallHistoryView extends LinearLayout {
    private static final int PREVIEW_COUNT = 3;
    private static final String[] PROJECTION = {
            Calls._ID, Calls.TYPE, Calls.DATE, Calls.DURATION
    };
    private final int headingColor;
    private final int secondaryColor;
    private final int accentColor;
    private final int surfaceColor;
    private AsyncTask<Void, Void, List<Call>> task;
    private CancellationSignal signal;
    private AlertDialog dialog;
    private List<String> numbers = Collections.emptyList();

    public ContactCallHistoryView(Context context, AttributeSet attrs) {
        super(context, attrs);
        headingColor = context.getColor(R.color.expressive_heading);
        secondaryColor = context.getColor(R.color.expressive_secondary);
        accentColor = context.getColor(R.color.expressive_accent);
        surfaceColor = context.getColor(R.color.expressive_surface);
        setOrientation(VERTICAL);
        setPadding(dp(16), dp(14), dp(16), dp(10));
        GradientDrawable background = new GradientDrawable();
        background.setColor(surfaceColor);
        background.setCornerRadius(dp(24));
        setBackground(background);
        setVisibility(GONE);
    }

    void load(Contact contact) {
        clear();
        if (contact == null || contact.isDirectoryEntry() || contact.isUserProfile()
                || getContext().checkSelfPermission(Manifest.permission.READ_CALL_LOG)
                        != PackageManager.PERMISSION_GRANTED) return;
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (RawContact raw : contact.getRawContacts()) {
            for (DataItem data : raw.getDataItems()) {
                if (!(data instanceof PhoneDataItem)) continue;
                String number = ((PhoneDataItem) data).getNumber();
                if (TextUtils.isEmpty(number)) continue;
                number = PhoneNumberUtils.extractNetworkPortion(number);
                if (!TextUtils.isEmpty(number)) unique.add(number);
            }
        }
        if (unique.isEmpty()) return;
        numbers = new ArrayList<>(unique);
        query(numbers, false);
    }

    void clear() {
        cancelQuery();
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
        numbers = Collections.emptyList();
        removeAllViews();
        setVisibility(GONE);
    }

    private void cancelQuery() {
        if (signal != null) signal.cancel();
        if (task != null) task.cancel(true);
        task = null;
        signal = null;
    }

    @Override protected void onDetachedFromWindow() {
        clear();
        super.onDetachedFromWindow();
    }

    private void query(List<String> contactNumbers, boolean all) {
        cancelQuery();
        final CancellationSignal request = new CancellationSignal();
        signal = request;
        final Context context = getContext().getApplicationContext();
        task = new AsyncTask<Void, Void, List<Call>>() {
            @Override protected List<Call> doInBackground(Void... unused) {
                Map<Long, Call> distinct = new LinkedHashMap<>();
                for (String number : contactNumbers) {
                    if (isCancelled()) return Collections.emptyList();
                    Uri.Builder uri = Uri.withAppendedPath(Calls.CONTENT_FILTER_URI, number)
                            .buildUpon();
                    if (!all) uri.appendQueryParameter("limit",
                            String.valueOf(PREVIEW_COUNT));
                    try (Cursor cursor = context.getContentResolver().query(uri.build(),
                            PROJECTION, null, null, Calls.DATE + " DESC", request)) {
                        while (cursor != null && cursor.moveToNext() && !isCancelled()) {
                            long id = cursor.getLong(0);
                            distinct.put(id, new Call(cursor.getInt(1),
                                    cursor.getLong(2), cursor.getLong(3)));
                        }
                    } catch (RuntimeException e) {
                        // Permission may be revoked or the provider unavailable.
                        return Collections.emptyList();
                    }
                }
                List<Call> result = new ArrayList<>(distinct.values());
                Collections.sort(result, (left, right) -> Long.compare(right.date, left.date));
                return result;
            }

            @Override protected void onPostExecute(List<Call> result) {
                if (signal != request || !isAttachedToWindow()) return;
                task = null;
                signal = null;
                if (all) showAll(result);
                else bindPreview(result);
            }
        };
        task.executeOnExecutor(AsyncTask.THREAD_POOL_EXECUTOR);
    }

    private void bindPreview(List<Call> calls) {
        removeAllViews();
        if (calls.isEmpty()) {
            setVisibility(GONE);
            return;
        }
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(16, headingColor);
        title.setTypeface(null, Typeface.BOLD);
        title.setText(R.string.expressive_call_history);
        header.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView seeAll = text(12, accentColor);
        seeAll.setText(R.string.expressive_call_history_see_all);
        seeAll.setGravity(Gravity.CENTER);
        seeAll.setMinHeight(dp(48));
        seeAll.setPadding(dp(8), 0, 0, 0);
        seeAll.setFocusable(true);
        seeAll.setOnClickListener(v -> query(new ArrayList<>(numbers), true));
        header.addView(seeAll, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        addView(header);
        for (int i = 0; i < Math.min(PREVIEW_COUNT, calls.size()); i++) {
            addView(row(calls.get(i)));
        }
        setVisibility(VISIBLE);
    }

    private void showAll(List<Call> calls) {
        if (dialog != null) dialog.dismiss();
        ListView list = new ListView(getContext());
        list.setDivider(null);
        list.setPadding(dp(12), dp(4), dp(12), dp(4));
        list.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return calls.size(); }
            @Override public Object getItem(int position) { return calls.get(position); }
            @Override public long getItemId(int position) { return position; }
            @Override public boolean isEnabled(int position) { return false; }
            @Override public View getView(int position, View recycled, ViewGroup parent) {
                return row(calls.get(position));
            }
        });
        dialog = new AlertDialog.Builder(getContext())
                .setTitle(R.string.expressive_call_history)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        if (calls.isEmpty()) dialog.setMessage(getContext().getString(R.string.expressive_call_history_empty));
        else dialog.setView(list);
        dialog.setOnDismissListener(d -> dialog = null);
        dialog.show();
    }

    private LinearLayout row(Call call) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        TextView arrow = text(22, accentColor);
        int label = R.string.expressive_call_history_other;
        String symbol = "↔";
        switch (call.type) {
            case Calls.INCOMING_TYPE:
                label = R.string.expressive_call_history_incoming;
                symbol = "↙";
                arrow.setTextColor(0xff43c878);
                break;
            case Calls.OUTGOING_TYPE:
                label = R.string.expressive_call_history_outgoing;
                symbol = "↗";
                break;
            case Calls.MISSED_TYPE:
                label = R.string.expressive_call_history_missed;
                symbol = "↗";
                arrow.setTextColor(0xffe57373);
                break;
            case Calls.REJECTED_TYPE:
                label = R.string.expressive_call_history_rejected;
                arrow.setTextColor(0xffe57373);
                break;
            case Calls.BLOCKED_TYPE:
                label = R.string.expressive_call_history_blocked;
                arrow.setTextColor(0xffe57373);
                break;
        }
        arrow.setText(symbol);
        arrow.setGravity(Gravity.CENTER);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow, new LayoutParams(dp(36), LayoutParams.WRAP_CONTENT));
        LinearLayout labels = new LinearLayout(getContext());
        labels.setOrientation(VERTICAL);
        TextView name = text(14, headingColor);
        name.setText(label);
        labels.addView(name);
        TextView date = text(12, secondaryColor);
        date.setText(DateUtils.formatDateTime(getContext(), call.date,
                DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH));
        labels.addView(date);
        LayoutParams labelsParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        labelsParams.setMarginStart(dp(8));
        row.addView(labels, labelsParams);
        if (call.duration > 0) {
            TextView duration = text(12, secondaryColor);
            duration.setGravity(Gravity.END);
            duration.setText(call.duration >= 60
                    ? getContext().getString(R.string.expressive_call_history_duration,
                            call.duration / 60, call.duration % 60)
                    : getContext().getString(R.string.expressive_call_history_seconds, call.duration));
            LayoutParams durationParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            durationParams.setMarginStart(dp(6));
            row.addView(duration, durationParams);
        }
        return row;
    }

    private TextView text(int size, int color) {
        TextView view = new TextView(getContext());
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class Call {
        final int type;
        final long date, duration;
        Call(int type, long date, long duration) {
            this.type = type;
            this.date = date;
            this.duration = duration;
        }
    }
}

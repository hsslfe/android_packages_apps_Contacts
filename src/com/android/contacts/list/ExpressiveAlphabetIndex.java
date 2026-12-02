package com.android.contacts.list;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ListView;
import android.widget.SectionIndexer;
import android.widget.HeaderViewListAdapter;
import android.widget.ListAdapter;
import com.android.contacts.R;

/** Compact outlined A-Z drag index with an ephemeral selected-letter preview. */
final class ExpressiveAlphabetIndex extends View {
    private final ListView list;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final int foreground, accent, onAccent, surface, outline;
    private int active = -1;

    ExpressiveAlphabetIndex(Context context, ListView list) {
        super(context);
        this.list = list;
        density = getResources().getDisplayMetrics().density;
        foreground = context.getColor(R.color.expressive_heading);
        accent = context.getColor(R.color.expressive_art_container);
        onAccent = context.getColor(R.color.expressive_art_icon);
        surface = context.getColor(R.color.expressive_surface);
        outline = context.getColor(R.color.expressive_secondary);
        setContentDescription(context.getString(R.string.expressive_alphabet_index));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        final float right = getWidth() - 3 * density;
        final float left = right - 25 * density;
        final float center = (left + right) / 2;
        final float step = getHeight() / 26f;
        if (step <= 0) return;
        final RectF bounds = new RectF(left, density, right, getHeight() - density);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(surface);
        canvas.drawRoundRect(bounds, 13 * density, 13 * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(outline);
        canvas.drawRoundRect(bounds, 13 * density, 13 * density, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(11 * density, step * .78f));
        for (int i = 0; i < 26; i++) {
            final float y = (i + .5f) * step;
            if (i == active) {
                paint.setColor(accent);
                canvas.drawCircle(center, y, Math.min(step / 2, 11 * density), paint);
            }
            paint.setColor(i == active ? onAccent : foreground);
            canvas.drawText(String.valueOf((char) ('A' + i)), center,
                    y - (paint.ascent() + paint.descent()) / 2, paint);
        }
        if (active >= 0) {
            final float radius = 24 * density;
            final float x = left - radius - 4 * density;
            final float y = Math.max(radius, Math.min(getHeight() - radius, (active + .5f) * step));
            paint.setColor(accent);
            canvas.drawCircle(x, y, radius, paint);
            paint.setColor(onAccent);
            paint.setTextSize(24 * density);
            canvas.drawText(String.valueOf((char) ('A' + active)), x,
                    y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (event.getX() < getWidth() - 32 * density) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                // Select immediately, then follow the drag.
                break;
            case MotionEvent.ACTION_MOVE:
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                active = -1;
                getParent().requestDisallowInterceptTouchEvent(false);
                invalidate();
                return true;
            default:
                return true;
        }
        final int next = Math.max(0, Math.min(25, (int)(event.getY() * 26 / Math.max(1, getHeight()))));
        if (next != active) {
            active = next;
            jumpToLetter((char) ('A' + next));
            invalidate();
        }
        return true;
    }

    private void jumpToLetter(char letter) {
        ListAdapter adapter = list.getAdapter();
        if (adapter instanceof HeaderViewListAdapter) {
            adapter = ((HeaderViewListAdapter) adapter).getWrappedAdapter();
        }
        if (!(adapter instanceof SectionIndexer)) return;
        final SectionIndexer index = (SectionIndexer) adapter;
        final Object[] sections = index.getSections();
        if (sections == null) return;
        int target = -1;
        for (int i = 0; i < sections.length; i++) {
            final String label = String.valueOf(sections[i]);
            if (label.isEmpty()) continue;
            final char first = Character.toUpperCase(label.charAt(0));
            if (first >= 'A' && first <= 'Z') {
                target = i;
                if (first >= letter) break;
            }
        }
        if (target < 0) return;
        final int pos = index.getPositionForSection(target);
        if (pos >= 0 && pos < adapter.getCount()) {
            list.setSelectionFromTop(pos + list.getHeaderViewsCount(), 0);
        }
    }
}

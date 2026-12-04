package com.android.contacts.list;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ListView;
import com.android.contacts.R;
import java.util.Arrays;

/** Compact favorites and alphabet fast-scroll rail for the unified contacts list. */
final class ExpressiveAlphabetIndex extends View {
    private static final String LETTERS = "★ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private final ListView list;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rail = new RectF();
    private final int[] rowLocation = new int[2];
    private final int[] railLocation = new int[2];
    private final float density;
    private final int foreground, accent, onAccent, surface, outline;
    private final int[] positions = new int[27];
    private int adapterOffset;
    private int active = -1;

    ExpressiveAlphabetIndex(Context context, ListView list) {
        super(context);
        this.list = list;
        density = getResources().getDisplayMetrics().density;
        foreground = context.getColor(R.color.expressive_accent);
        accent = context.getColor(R.color.expressive_art_container);
        onAccent = context.getColor(R.color.expressive_art_icon);
        surface = context.getColor(R.color.expressive_surface);
        outline = context.getColor(R.color.expressive_secondary);
        // This custom canvas already resolves night-qualified resources. Automatic
        // Force Dark can invert the filled rail without correcting its text.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setForceDarkAllowed(false);
        }
        Arrays.fill(positions, -1);
        setContentDescription(context.getString(R.string.expressive_alphabet_index));
    }

    void setPositions(int[] offsets, int offset) {
        Arrays.fill(positions, -1);
        if (offsets != null) System.arraycopy(offsets, 0, positions, 0,
                Math.min(positions.length, offsets.length));
        adapterOffset = offset;
        invalidate();
    }

    private void updateRail() {
        // Keep the touch geometry fixed during a drag, even when the list jumps.
        if (active >= 0) return;
        ContactListItemView firstContact = null;
        for (int i = 0; i < list.getChildCount(); i++) {
            final View child = list.getChildAt(i);
            if (child instanceof ContactListItemView && child.getBottom() > 0) {
                firstContact = (ContactListItemView) child;
                break;
            }
        }
        if (firstContact == null || getHeight() <= 0) {
            rail.setEmpty();
            return;
        }

        // The contact card drawable is inset 3dp at its top. Align the rail with
        // that visible edge, not a percentage of the screen or the intro header.
        firstContact.getLocationInWindow(rowLocation);
        getLocationInWindow(railLocation);
        final float end = getHeight() - 112 * density;
        final float baseTop = 4 * density;
        // Limit the expanded rail so the star rests where B would have been
        // in the previous full-height layout. Keep the bottom edge unchanged.
        final float fullStep = Math.max(0, (end - baseTop - 8 * density) / LETTERS.length());
        final float expandedTop = baseTop
                + 2 * fullStep / (1f - .5f / LETTERS.length());
        final float top = Math.max(expandedTop,
                rowLocation[1] - railLocation[1] + 3 * density);
        // Center the whole pill in the actual gutter between the visible card
        // edge and the right edge of this full-width list container.
        // Both normal and selected contact card drawables have an 8dp right inset.
        final float cardRight = rowLocation[0] - railLocation[0]
                + firstContact.getWidth() - firstContact.getExpressiveCardRightInset()
                - Math.round(8 * density);
        final float screenRight = getWidth();
        final float gutter = screenRight - cardRight;
        final float width = Math.min(21 * density, gutter - .5f * density);
        if (end <= top || width <= 0) {
            rail.setEmpty();
            return;
        }
        final float center = (cardRight + screenRight) / 2f;
        rail.set(center - width / 2f, top, center + width / 2f, end);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        updateRail();
        if (rail.height() < 27 * 6 * density) return;
        final float center = rail.centerX();
        final float step = (rail.height() - 8 * density) / 27f;
        final float start = rail.top + 4 * density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(surface);
        canvas.drawRoundRect(rail, 11 * density, 11 * density, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(.5f * density);
        paint.setColor((outline & 0x00ffffff) | 0x80000000);
        canvas.drawRoundRect(rail, 11 * density, 11 * density, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(11 * density, step * .82f));
        for (int i = 0; i < 27; i++) {
            float y = start + (i + .5f) * step;
            if (i == active) {
                paint.setColor(accent);
                canvas.drawCircle(center, y, Math.min(step / 2, 9 * density), paint);
            }
            paint.setColor(i == active ? onAccent : foreground);
            paint.setAlpha(i == active || positions[i] >= 0 ? 255 : 200);
            canvas.drawText(LETTERS.substring(i, i + 1), center,
                    y - (paint.ascent() + paint.descent()) / 2, paint);
        }
        paint.setAlpha(255);
        if (active >= 0) {
            float radius = 20 * density;
            float x = rail.left - radius - 4 * density;
            float y = start + (active + .5f) * step;
            paint.setColor(accent);
            canvas.drawCircle(x, y, radius, paint);
            paint.setColor(onAccent);
            paint.setTextSize(22 * density);
            canvas.drawText(LETTERS.substring(active, active + 1), x,
                    y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        updateRail();
        if (rail.height() < 27 * 6 * density) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (event.getX() < rail.left - 5 * density || !rail.contains(
                        rail.centerX(), event.getY())) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (active < 0) return false;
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
        final float step = (rail.height() - 8 * density) / 27f;
        int next = Math.max(0, Math.min(26,
                (int)((event.getY() - rail.top - 4 * density) / step)));
        if (next != active) {
            active = next;
            int target = positions[next];
            if (next > 0 && target < 0) {
                for (int i = next + 1; i < positions.length && target < 0; i++) {
                    target = positions[i];
                }
                for (int i = next - 1; i > 0 && target < 0; i--) target = positions[i];
            }
            if (target >= 0) {
                int position = target + adapterOffset + list.getHeaderViewsCount();
                if (position < list.getCount()) list.setSelectionFromTop(position, 0);
            }
            invalidate();
        }
        return true;
    }
}

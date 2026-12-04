package com.android.contacts.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.widget.ImageView;

import com.android.contacts.R;
import com.android.contacts.lettertiles.LetterTileDrawable;

/**
 * An {@link ImageView} designed to display QuickContact's contact photo. When requested to draw
 * {@link LetterTileDrawable}'s, this class instead draws a different default avatar drawable.
 *
 * In addition to supporting {@link ImageView#setColorFilter} this also supports a {@link #setTint}
 * method.
 *
 * This entire class can be deleted once use of LetterTileDrawable is no longer used
 * inside QuickContactsActivity at all.
 */
public class QuickContactImageView extends ImageView {

    private Drawable mOriginalDrawable;
    private BitmapDrawable mBitmapDrawable;
    private int mTintColor;
    private boolean mIsBusiness;
    private final Paint mHeroPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF mHeroBounds = new RectF();
    private final android.graphics.Path mPhotoClip = new android.graphics.Path();
    private Drawable mIllustration;
    private PorterDuffColorFilter mBusinessIconTint;
    private final int mHeroContainer;
    private int mAvatarBottomLimit = Integer.MAX_VALUE;
    private boolean mCompactEditorAvatar;

    public void setCompactEditorAvatar(boolean compact) {
        mCompactEditorAvatar = compact;
        invalidate();
    }

    public void setAvatarBottomLimit(int bottomLimit) {
        if (mAvatarBottomLimit != bottomLimit) {
            mAvatarBottomLimit = bottomLimit;
            invalidate();
        }
    }

    public QuickContactImageView(Context context) {
        this(context, null);
    }

    public QuickContactImageView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public QuickContactImageView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        mIllustration = context.getDrawable(R.drawable.expressive_contact_illustration);
        mHeroContainer = context.getColor(R.color.expressive_art_container);
        mBusinessIconTint = new PorterDuffColorFilter(context.getColor(R.color.expressive_art_icon), PorterDuff.Mode.SRC_IN);
    }

    public void setTint(int color) {
        final int surface = getContext().getColor(R.color.background_primary);
        if (!(getBackground() instanceof ColorDrawable)
                || ((ColorDrawable) getBackground()).getColor() != surface) {
            setBackgroundColor(surface);
        }
        mTintColor = color;
        postInvalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mOriginalDrawable == null || mIllustration == null) return;
        final float density = getResources().getDisplayMetrics().density;
        final float top = (mCompactEditorAvatar ? 16 : 56) * density;
        final boolean portrait = mCompactEditorAvatar || !getResources().getBoolean(R.bool.quickcontact_two_panel);
        final float bottom = portrait ? Math.min(getHeight(), mAvatarBottomLimit)
                : Math.min(getHeight() - 70 * density, mAvatarBottomLimit);
        final float size = Math.min((portrait ? 100 : 112) * density,
                Math.min(getWidth() * .50f, bottom - top));
        if (size <= 8 * density) return;
        final float cx = getWidth() / 2f;
        final float cy = mCompactEditorAvatar ? (top + bottom) / 2f
                : portrait ? bottom - size / 2f : (top + bottom) / 2f;
        final int alpha = Math.min(255, Math.round(size / (80 * density) * 255));
        final int left = Math.round(cx - size / 2);
        final int upper = Math.round(cy - size / 2);
        if (!isBasedOffLetterTile() && mBitmapDrawable != null
                && mBitmapDrawable.getBitmap() != null) {
            final int save = canvas.save();
            final android.graphics.Path circle = mPhotoClip;
            circle.reset();
            circle.addCircle(cx, cy, size / 2f, android.graphics.Path.Direction.CW);
            canvas.clipPath(circle);
            mHeroPaint.setColorFilter(null);
            mHeroPaint.setAlpha(alpha);
            mHeroBounds.set(left, upper, left + size, upper + size);
            canvas.drawBitmap(mBitmapDrawable.getBitmap(), null, mHeroBounds, mHeroPaint);
            canvas.restoreToCount(save);
        } else if (!mIsBusiness) {
            mIllustration.setBounds(left, upper, left + Math.round(size), upper + Math.round(size));
            mIllustration.setAlpha(alpha);
            mIllustration.draw(canvas);
        } else if (mBitmapDrawable != null && mBitmapDrawable.getBitmap() != null) {
            mHeroPaint.setColor(mHeroContainer);
            mHeroPaint.setAlpha(alpha);
            canvas.drawCircle(cx, cy, size * .46f, mHeroPaint);
            mHeroPaint.setColorFilter(mBusinessIconTint);
            mHeroBounds.set(cx - size * .34f, cy - size * .34f,
                    cx + size * .34f, cy + size * .34f);
            canvas.drawBitmap(mBitmapDrawable.getBitmap(), null, mHeroBounds, mHeroPaint);
            mHeroPaint.setColorFilter(null);
        }
    }

    public boolean isBasedOffLetterTile() {
        return mOriginalDrawable instanceof LetterTileDrawable;
    }

    public void setIsBusiness(boolean isBusiness) {
        mIsBusiness = isBusiness;
    }

    @Override
    public void setImageDrawable(Drawable drawable) {
        // There is no way to avoid all this casting. Blending modes aren't equally
        // supported for all drawable types.
        final BitmapDrawable bitmapDrawable;
        if (drawable == null || drawable instanceof BitmapDrawable) {
            bitmapDrawable = (BitmapDrawable) drawable;
        } else if (drawable instanceof LetterTileDrawable) {
            if (!mIsBusiness) {
                bitmapDrawable = (BitmapDrawable) getResources().getDrawable(
                        R.drawable.person_white_540dp);
            } else {
                bitmapDrawable = (BitmapDrawable) getResources().getDrawable(
                        R.drawable.generic_business_white_540dp);
            }
        } else {
            throw new IllegalArgumentException("Does not support this type of drawable");
        }

        mOriginalDrawable = drawable;
        mBitmapDrawable = bitmapDrawable;
        setTint(mTintColor);
        super.setImageDrawable(bitmapDrawable);
    }

    @Override
    public Drawable getDrawable() {
        return mOriginalDrawable;
    }
}

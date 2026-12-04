/*
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.contacts.preference;

import android.app.Fragment;
import android.app.FragmentManager;
import android.database.Cursor;
import android.os.Bundle;
import android.provider.ContactsContract.DisplayNameSources;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.widget.Toolbar;

import com.android.contacts.R;
import com.android.contacts.preference.DisplayOptionsPreferenceFragment.ProfileListener;
import com.android.contacts.preference.DisplayOptionsPreferenceFragment.ProfileQuery;

/** Hosts the original settings fragments inside the navigation drawer content. */
public final class SettingsPanelFragment extends Fragment implements ProfileListener {
    private static final String TAG_DISPLAY = "panel-display-options";
    private static final String TAG_ABOUT = "panel-about";
    private static final String ARG_PROFILE = "profile";
    private static final String ARG_AVAILABLE = "available";
    private Toolbar mToolbar;

    public static SettingsPanelFragment newInstance(String profileExtra, boolean available) {
        final SettingsPanelFragment fragment = new SettingsPanelFragment();
        final Bundle args = new Bundle();
        args.putString(ARG_PROFILE, profileExtra);
        args.putBoolean(ARG_AVAILABLE, available);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        return inflater.inflate(R.layout.contacts_settings_panel, container, false);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        super.onViewCreated(view, state);
        mToolbar = view.findViewById(R.id.settings_panel_toolbar);
        mToolbar.setTitleTextColor(getActivity().getColor(R.color.expressive_heading));
        final android.graphics.drawable.Drawable back = getActivity().getDrawable(
                R.drawable.quantum_ic_arrow_back_vd_theme_24);
        if (back != null) {
            back.mutate().setTint(getActivity().getColor(R.color.expressive_heading));
            mToolbar.setNavigationIcon(back);
        }
        mToolbar.setNavigationContentDescription(
                androidx.appcompat.R.string.abc_action_bar_up_description);
        mToolbar.setNavigationOnClickListener(v -> getActivity().onBackPressed());
        updateTitle();
    }

    @Override
    public void onActivityCreated(Bundle state) {
        super.onActivityCreated(state);
        final FragmentManager fm = getChildFragmentManager();
        if (fm.findFragmentById(R.id.settings_panel_content) == null) {
            final Bundle args = getArguments();
            fm.beginTransaction().add(R.id.settings_panel_content,
                    DisplayOptionsPreferenceFragment.newInstance(
                            args.getString(ARG_PROFILE), args.getBoolean(ARG_AVAILABLE)),
                    TAG_DISPLAY).commit();
            fm.executePendingTransactions();
        }
        updateTitle();
    }

    void showAboutFragment() {
        final FragmentManager fm = getChildFragmentManager();
        if (fm.findFragmentByTag(TAG_ABOUT) != null) return;
        fm.beginTransaction().replace(R.id.settings_panel_content,
                AboutPreferenceFragment.newInstance(), TAG_ABOUT)
                .addToBackStack(TAG_ABOUT).commit();
        fm.executePendingTransactions();
        updateTitle();
    }

    public boolean isShowingAbout() {
        return getChildFragmentManager().getBackStackEntryCount() > 0;
    }

    public boolean navigateBack() {
        final FragmentManager fm = getChildFragmentManager();
        if (fm.getBackStackEntryCount() == 0) return false;
        fm.popBackStackImmediate();
        updateTitle();
        return true;
    }

    private void updateTitle() {
        if (mToolbar != null) {
            mToolbar.setTitle(getChildFragmentManager().findFragmentByTag(TAG_ABOUT) != null
                    ? R.string.setting_about : R.string.activity_title_settings);
        }
    }

    @Override
    public void onProfileLoaded(Cursor cursor) {
        final DisplayOptionsPreferenceFragment fragment = (DisplayOptionsPreferenceFragment)
                getChildFragmentManager().findFragmentByTag(TAG_DISPLAY);
        if (fragment == null) return;
        boolean hasProfile = false;
        String displayName = null;
        long contactId = -1;
        int displayNameSource = DisplayNameSources.UNDEFINED;
        if (cursor != null && cursor.moveToFirst()) {
            hasProfile = cursor.getInt(ProfileQuery.CONTACT_IS_USER_PROFILE) == 1;
            displayName = cursor.getString(ProfileQuery.CONTACT_DISPLAY_NAME);
            contactId = cursor.getLong(ProfileQuery.CONTACT_ID);
            displayNameSource = cursor.getInt(ProfileQuery.DISPLAY_NAME_SOURCE);
        }
        if (hasProfile && TextUtils.isEmpty(displayName)) {
            displayName = getString(R.string.missing_name);
        }
        fragment.updateMyInfoPreference(hasProfile, displayName, contactId, displayNameSource);
    }

    @Override
    public void onDestroyView() {
        mToolbar = null;
        super.onDestroyView();
    }
}

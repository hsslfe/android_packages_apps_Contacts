/*
 * Copyright (C) 2011 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.contacts.list;

import android.content.Context;
import android.content.CursorLoader;
import android.database.Cursor;
import android.database.MergeCursor;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.provider.ContactsContract.Contacts;

import com.google.common.collect.Lists;

import java.util.List;

/**
 * A loader for use in the default contact list, which will also query for favorite contacts
 * if configured to do so.
 */
public class FavoritesAndContactsLoader extends CursorLoader {

    private boolean mLoadFavorites;

    private String[] mProjection;
    private volatile int[] mAlphabetPositions = new int[27];

    public int[] getAlphabetPositions() {
        return mAlphabetPositions.clone();
    }


    public FavoritesAndContactsLoader(Context context) {
        super(context);
    }

    /** Whether to load favorites and merge results in before any other results. */
    public void setLoadFavorites(boolean flag) {
        mLoadFavorites = flag;
    }

    public void setProjection(String[] projection) {
        super.setProjection(projection);
        mProjection = projection;
    }

    @Override
    public Cursor loadInBackground() {
        List<Cursor> cursors = Lists.newArrayList();
        if (mLoadFavorites) {
            cursors.add(loadFavoritesContacts());
        }
        final Cursor contactsCursor = loadContacts();
        cursors.add(contactsCursor);
        final Cursor merged = new MergeCursor(cursors.toArray(new Cursor[cursors.size()])) {
            @Override
            public Bundle getExtras() {
                // Need to get the extras from the contacts cursor.
                return contactsCursor == null ? new Bundle() : contactsCursor.getExtras();
            }
        };
        // Home lists are sorted with starred contacts first, not globally by letter.
        // Compute actual cursor offsets instead of using provider section counts.
        final int[] positions = new int[27];
        final int[] fallback = new int[27];
        java.util.Arrays.fill(positions, -1);
        java.util.Arrays.fill(fallback, -1);
        try {
            if (merged.getColumnCount() > ContactListAdapter.ContactQuery.CONTACT_STARRED) {
                while (merged.moveToNext()) {
                    final int position = merged.getPosition();
                    final boolean starred = merged.getInt(ContactListAdapter.ContactQuery.CONTACT_STARRED) != 0;
                    if (starred && positions[0] < 0) positions[0] = position;
                    final String name = merged.getString(ContactListAdapter.ContactQuery.CONTACT_DISPLAY_NAME);
                    if (name == null || name.isEmpty()) continue;
                    final String normalized = java.text.Normalizer.normalize(name.trim(),
                            java.text.Normalizer.Form.NFD);
                    if (normalized.isEmpty()) continue;
                    final char letter = Character.toUpperCase(normalized.charAt(0));
                    if (letter < 'A' || letter > 'Z') continue;
                    final int slot = letter - 'A' + 1;
                    if (!starred && positions[slot] < 0) positions[slot] = position;
                    if (starred && fallback[slot] < 0) fallback[slot] = position;
                }
            }
        } catch (RuntimeException ignored) {
            // A changing or unavailable cursor must not break contact loading.
        } finally {
            try { merged.moveToPosition(-1); } catch (RuntimeException ignored) { }
        }
        for (int i = 1; i < positions.length; i++) {
            if (positions[i] < 0) positions[i] = fallback[i];
        }
        mAlphabetPositions = positions;
        return merged;
    }

    private Cursor loadContacts() {
        // ContactsCursor.loadInBackground() can return null; MergeCursor
        // correctly handles null cursors.
        try {
            return super.loadInBackground();

        } catch (NullPointerException | SQLiteException | SecurityException e) {
            // Ignore NPEs, SQLiteExceptions and SecurityExceptions thrown by providers
        }
        return null;
    }

    private Cursor loadFavoritesContacts() {
        final StringBuilder selection = new StringBuilder();
        selection.append(Contacts.STARRED + "=?");
        final ContactListFilter filter =
                ContactListFilterController.getInstance(getContext()).getFilter();
        if (filter != null && filter.filterType == ContactListFilter.FILTER_TYPE_CUSTOM) {
            selection.append(" AND ").append(Contacts.IN_VISIBLE_GROUP + "=1");
        }
        return getContext().getContentResolver().query(
                Contacts.CONTENT_URI, mProjection, selection.toString(), new String[]{"1"},
                getSortOrder());
    }
}

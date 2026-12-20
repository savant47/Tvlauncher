package com.asser.launcher;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.widget.GridView;

/**
 * Custom GridView fixing Android 4.4.4 (API 19) KitKat RTL D-pad bug where
 * DPAD_LEFT and DPAD_RIGHT move opposite to the visual screen direction.
 */
public final class RtlSafeGridView extends GridView {
    public interface OnEscapeUpListener {
        void onEscapeUp();
    }

    private OnEscapeUpListener escapeUpListener;

    public RtlSafeGridView(Context context) {
        super(context);
        setDescendantFocusability(FOCUS_BEFORE_DESCENDANTS);
        setFocusable(true);
        setFocusableInTouchMode(false);
    }

    public void setOnEscapeUpListener(OnEscapeUpListener listener) {
        this.escapeUpListener = listener;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        int count = getCount();
        int sel = getSelectedItemPosition();
        if (count == 0) {
            return super.onKeyDown(keyCode, event);
        }
        if (sel == INVALID_POSITION) {
            setSelection(0);
            return true;
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int wantDir = (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) ? 1 : -1;
            int target = findVisualHorizontalNeighbor(sel, wantDir);
            if (target != INVALID_POSITION && target != sel) {
                setSelection(target);
                DiagnosticLogger.log("NAV", "Grid " + (wantDir > 0 ? "RIGHT" : "LEFT")
                        + " " + sel + " -> " + target);
                return true;
            }
            return true; // stay cleanly inside row edge
        }

        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            int cols = Math.max(1, getNumColumns());
            if (sel < cols && escapeUpListener != null) {
                escapeUpListener.onEscapeUp();
                return true;
            }
        }

        return super.onKeyDown(keyCode, event);
    }

    /**
     * Resolves the neighbor strictly by visual screen X coordinate so movement matches
     * the viewer's eyes regardless of KitKat RTL mirroring quirks.
     */
    private int findVisualHorizontalNeighbor(int selectedPos, int wantDir) {
        int first = getFirstVisiblePosition();
        int childCount = getChildCount();
        int selectedChildIdx = selectedPos - first;

        if (selectedChildIdx >= 0 && selectedChildIdx < childCount) {
            View cur = getChildAt(selectedChildIdx);
            if (cur != null) {
                int[] curLoc = new int[2];
                cur.getLocationOnScreen(curLoc);
                int curCenterX = curLoc[0] + cur.getWidth() / 2;
                int curCenterY = curLoc[1] + cur.getHeight() / 2;
                int rowTolerance = Math.max(24, cur.getHeight() / 2);

                int bestPos = INVALID_POSITION;
                int bestDx = Integer.MAX_VALUE;
                int[] candLoc = new int[2];

                for (int i = 0; i < childCount; i++) {
                    int pos = first + i;
                    if (pos == selectedPos) continue;
                    View cand = getChildAt(i);
                    if (cand == null) continue;
                    cand.getLocationOnScreen(candLoc);
                    int candCenterY = candLoc[1] + cand.getHeight() / 2;
                    if (Math.abs(candCenterY - curCenterY) > rowTolerance) continue;

                    int candCenterX = candLoc[0] + cand.getWidth() / 2;
                    int dx = candCenterX - curCenterX;
                    if (wantDir > 0 && dx > 4 && dx < bestDx) {
                        bestDx = dx;
                        bestPos = pos;
                    } else if (wantDir < 0 && dx < -4 && Math.abs(dx) < bestDx) {
                        bestDx = Math.abs(dx);
                        bestPos = pos;
                    }
                }
                if (bestPos != INVALID_POSITION) {
                    return bestPos;
                }
                return selectedPos;
            }
        }

        // Fallback math when view isn't measured yet
        boolean rtl = false;
        if (android.os.Build.VERSION.SDK_INT >= 17) {
            rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        }
        int indexStep = rtl ? -wantDir : wantDir;
        int next = selectedPos + indexStep;
        if (next >= 0 && next < getCount()) {
            return next;
        }
        return selectedPos;
    }
}

package com.wulaxy.xueqingime;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import java.util.List;

/**
 * 自绘网格的无障碍虚拟节点提供器:只暴露宿主当前可见格,每格带
 * contentDescription,支持无障碍点击/长按与焦点事件。
 */
public final class GridAccessibilityProvider extends AccessibilityNodeProvider {
    public static final class Cell {
        public final int id;
        public final Rect bounds;
        public final String description;
        public final boolean pinned;

        public Cell(int id, Rect bounds, String description, boolean pinned) {
            this.id = id;
            this.bounds = bounds;
            this.description = description;
            this.pinned = pinned;
        }
    }

    public interface Host {
        View hostView();
        List<Cell> visibleCells();
        Cell findCell(int id);
        void clickCell(int id);
        void longClickCell(int id);
    }

    private final Host host;
    private int focusedId = Integer.MIN_VALUE;

    public GridAccessibilityProvider(Host host) {
        this.host = host;
    }

    @Override
    public AccessibilityNodeInfo createAccessibilityNodeInfo(
            int virtualViewId) {
        View v = host.hostView();
        if (v == null) return null;
        if (virtualViewId == HOST_VIEW_ID) {
            AccessibilityNodeInfo node = v.createAccessibilityNodeInfo();
            if (node == null) return null;
            for (Cell cell : host.visibleCells()) {
                node.addChild(v, cell.id);
            }
            return node;
        }
        Cell cell = host.findCell(virtualViewId);
        if (cell == null) return null;
        AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain();
        node.setSource(v, cell.id);
        node.setParent(v);
        node.setPackageName(v.getContext().getPackageName());
        node.setClassName("android.widget.Button");
        node.setContentDescription(cell.description);
        node.setVisibleToUser(true);
        node.setEnabled(true);
        node.setClickable(true);
        node.setLongClickable(true);
        node.setFocusable(true);
        node.setAccessibilityFocused(focusedId == cell.id);
        node.setBoundsInParent(new Rect(cell.bounds));
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        Rect screen = new Rect(cell.bounds);
        screen.offset(loc[0], loc[1]);
        node.setBoundsInScreen(screen);
        node.addAction(AccessibilityNodeInfo.ACTION_CLICK);
        node.addAction(AccessibilityNodeInfo.ACTION_LONG_CLICK);
        node.addAction(focusedId == cell.id
                ? AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                : AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS);
        return node;
    }

    @Override
    public boolean performAction(int virtualViewId, int action,
                                 Bundle arguments) {
        View v = host.hostView();
        if (v == null) return false;
        if (virtualViewId == HOST_VIEW_ID) {
            return v.performAccessibilityAction(action, arguments);
        }
        Cell cell = host.findCell(virtualViewId);
        if (cell == null) return false;
        switch (action) {
            case AccessibilityNodeInfo.ACTION_CLICK:
                host.clickCell(cell.id);
                return true;
            case AccessibilityNodeInfo.ACTION_LONG_CLICK:
                host.longClickCell(cell.id);
                return true;
            case AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS:
                if (focusedId == cell.id) return false;
                focusedId = cell.id;
                sendEvent(v, cell.id,
                        AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);
                return true;
            case AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS:
                if (focusedId != cell.id) return false;
                focusedId = Integer.MIN_VALUE;
                sendEvent(v, cell.id,
                        AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);
                return true;
            default:
                return false;
        }
    }

    private void sendEvent(View v, int id, int type) {
        Cell cell = host.findCell(id);
        AccessibilityEvent event = AccessibilityEvent.obtain(type);
        event.setPackageName(v.getContext().getPackageName());
        event.setClassName("android.widget.Button");
        if (cell != null) event.setContentDescription(cell.description);
        if (v.getParent() != null) {
            v.getParent().requestSendAccessibilityEvent(v, event);
        }
    }
}

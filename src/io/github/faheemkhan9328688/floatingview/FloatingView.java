package com.jdl.FloatingView;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.View.OnClickListener;
import android.view.View.OnTouchListener;
import android.widget.FrameLayout;
import android.widget.RelativeLayout;
import android.widget.RelativeLayout.LayoutParams;

import static android.content.Context.WINDOW_SERVICE;

import com.google.appinventor.components.annotations.DesignerComponent;
import com.google.appinventor.components.annotations.SimpleEvent;
import com.google.appinventor.components.annotations.SimpleFunction;
import com.google.appinventor.components.annotations.SimpleObject;
import com.google.appinventor.components.annotations.SimpleProperty;
import com.google.appinventor.components.annotations.UsesPermissions;
import com.google.appinventor.components.annotations.Extension;

import com.google.appinventor.components.common.ComponentCategory;
import com.google.appinventor.components.runtime.ActivityResultListener;
import com.google.appinventor.components.runtime.AndroidNonvisibleComponent;
import com.google.appinventor.components.runtime.AndroidViewComponent;
import com.google.appinventor.components.runtime.ComponentContainer;
import com.google.appinventor.components.runtime.EventDispatcher;
import com.google.appinventor.components.runtime.OnDestroyListener;
import com.google.appinventor.components.runtime.util.YailList;

@DesignerComponent(
        version = 1,
        description = "Floating View <br> Developed by Jarlisson",
        category = ComponentCategory.EXTENSION,
        nonVisible = true,
        iconName = "aiwebres/icon.png",
        helpUrl = "https://github.com/jarlisson2/FloatingViewAIX")
@UsesPermissions(
        permissionNames = "android.permission.SYSTEM_ALERT_WINDOW")
        
@SuppressWarnings("deprecation")
  @Extension
        
@SimpleObject(external = true)
        @UsesXmls(xmls = "com_jdl_floatingview_com_fatranslator_smartocr_accessibility_service_config.xml")
        

public class FloatingView extends AndroidNonvisibleComponent
        implements ActivityResultListener, OnDestroyListener {

    public Activity activity;
    public Context context;
    public ComponentContainer container;
    public boolean isRepl = false;

    private static final int REQUEST_CODE_DRAW_OVERLAY_PERMISSION = 5;

    private static boolean mIsFloatViewShowing = false;

    private boolean clickable = false;
    private boolean mTouchMoved = false;
    private boolean mWasPinching = false;
    private boolean mTouchActive = false;

    private int mFloatViewLastX;
    private int mFloatViewLastY;
    private int mFloatViewFirstX;
    private int mFloatViewFirstY;

    // Pinch resize variables
    private float mInitialPinchDistance = 0f;
    private int mInitialWindowWidth = 0;
    private int mInitialWindowHeight = 0;

    private WindowManager mWindowManager;
    private WindowManager.LayoutParams params;
    private RelativeLayout rl;
    private ViewGroup viewParent;
    private int indexChild;
    private View viewHV;

    private int requestCode = 0;

    public FloatingView(ComponentContainer container) {
        super(container.$form());

        context = container.$context();
        this.container = container;
        activity = (Activity) context;

        form.registerForOnDestroy(this);
    }

    @SimpleFunction(description = "Initializes the component you want to float.")
    public void SetupView(
            AndroidViewComponent viewComponent,
            boolean clickable,
            int positionX,
            int positionY) {

        if (viewComponent == null) {
            return;
        }

        viewHV = viewComponent.getView();
        this.clickable = clickable;

        floatViewHV(positionX, positionY);
    }

    @SimpleFunction(description = "Displays the floating component.")
    public void ShowFloatingView() {
        if (checkDrawOverlayPermission(true)) {
            showFloatView();
        }
    }

    @SimpleFunction(description = "Through this block it is possible to overlap any visible component on another.\nmargins (list):\n\tindex 1 -> margin left (number)\n\tindex 2 -> margin top (number)\n\tindex 3 -> margin right(number)\n\tindex 4 -> margin bottom(number)\ngravity (number):\n\t0  -> TOP-LEFT\n\t1  -> TOP-CENTER\n\t2  -> TOP-RIGHT\n\t3  -> CENTER-LEFT\n\t4  -> CENTER\n\t5  -> CENTER-RIGHT\n\t6  -> BOTTOM-LEFT\n\t7  -> BOTTOM-CENTER\n\t8  -> BOTTOM-RIGHT\n")
    public void OverlapView(
            AndroidViewComponent mainComponent,
            AndroidViewComponent childComponent,
            YailList margins,
            int gravity) {

        overlapView(mainComponent, childComponent, margins, gravity);
    }

    @SimpleFunction(description = "Hides the floating component.")
    public void DismissViewFloating() {
        dismissFloatView();
    }

    @SimpleFunction(description = "Checks whether the overlay permission is active.")
    public boolean CheckDrawOverlayPermission() {
        return checkDrawOverlayPermission(false);
    }

    @SimpleFunction(description = "Redirects to application settings to allow overlay permission.")
    public void RequestDrawOverlayPermission() {
        checkDrawOverlayPermission(true);
    }

    @SimpleFunction(description = "Gets the X coordinate that the floating view is in.")
    public int GetPositionX() {
        return params != null ? params.x : 0;
    }

    @SimpleFunction(description = "Gets the Y coordinate that the floating view is in.")
    public int GetPositionY() {
        return params != null ? params.y : 0;
    }

    @SimpleFunction(description = "Moves the floating view to the indicated coordinates.")
    public void SetPosition(int x, int y) {

        if (params == null) {
            return;
        }

        params.x = x;
        params.y = y;

        if (mWindowManager != null && rl != null && mIsFloatViewShowing) {
            try {
                PositionMoved(params.x, params.y);
                mWindowManager.updateViewLayout(rl, params);
            } catch (RuntimeException e) {
                Log.e("FloatingView", "Unable to move floating window", e);
            }
        }
    }

    @SimpleProperty(description = "Adjusts whether the floating view is clickable.")
    public void SetClickable(final boolean clickable) {
        this.clickable = clickable;
    }

    @SimpleProperty(description = "Checks whether the floating view is clickable.")
    public boolean GetClickable() {
        return clickable;
    }

    @SimpleProperty(description = "Checks if the floating view is present on the screen.")
    public boolean GetFloatingViewVisible() {
        return mIsFloatViewShowing;
    }

    @SimpleEvent(description = "View moved from position.")
    public void PositionMoved(int x, int y) {
        EventDispatcher.dispatchEvent(this, "PositionMoved", x, y);
    }

    @SimpleEvent(description = "Executes after clicking on the floating component.")
    public void ClickView() {
        EventDispatcher.dispatchEvent(this, "ClickView");
    }

    @SimpleFunction(description = "Returns the floating window to the screen.")
    public void RestoreFloatingView() {

        if (activity == null) {
            return;
        }

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                if (rl == null) {
                    return;
                }

                try {
                    if (mIsFloatViewShowing && mWindowManager != null) {
                        mWindowManager.removeViewImmediate(rl);
                    }
                } catch (RuntimeException e) {
                    Log.e("FloatingView", "Unable to remove floating view", e);
                }

                mIsFloatViewShowing = false;

                if (viewHV != null && viewHV.getParent() == rl) {
                    rl.removeView(viewHV);
                }

                View view = null;

                if (viewHV instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) viewHV;

                    if (group.getChildCount() > 0) {
                        view = group.getChildAt(0);
                    }
                } else {
                    view = viewHV;
                }

                if (view != null) {
                    view.setOnClickListener(null);
                    view.setOnTouchListener(null);
                }

                if (viewParent != null && viewHV != null
                        && viewHV.getParent() == null) {
                    try {
                        viewParent.addView(viewHV, indexChild);
                    } catch (RuntimeException e) {
                        Log.e("FloatingView", "Unable to restore original view", e);
                    }
                }

                rl = null;
                mInitialPinchDistance = 0f;
                mTouchActive = false;
            }
        });
    }

    @SimpleFunction(description = "Prompts to focus on the floating window.")
    public void RequestFocusFloatingView() {

        if (mIsFloatViewShowing && activity != null) {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mWindowManager != null && rl != null && params != null) {
                        try {
                            params.flags = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
                            mWindowManager.updateViewLayout(rl, params);
                        } catch (RuntimeException e) {
                            Log.e("FloatingView", "Unable to focus floating window", e);
                        }
                    }
                }
            });
        }
    }

    @SimpleFunction(description = "Loses focus on the floating window.")
    public void LoseFocusFloatingView() {

        if (mIsFloatViewShowing && activity != null) {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mWindowManager != null && rl != null && params != null) {
                        try {
                            rl.clearFocus();

                            params.flags =
                                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;

                            mWindowManager.updateViewLayout(rl, params);
                        } catch (RuntimeException e) {
                            Log.e("FloatingView", "Unable to remove focus", e);
                        }
                    }
                }
            });
        }
    }

    @SimpleFunction(description = "Sets the actual size of the floating window.")
    public void SetFloatingViewSize(int width, int height) {

        if (activity == null || rl == null || params == null
                || mWindowManager == null || !mIsFloatViewShowing) {
            return;
        }

        try {
            DisplayMetrics metrics = new DisplayMetrics();
            mWindowManager.getDefaultDisplay().getRealMetrics(metrics);

            float density = Resources.getSystem().getDisplayMetrics().density;

            int maxWidth = metrics.widthPixels;
            int maxHeight = metrics.heightPixels;

            int minWidth = (int) (150 * density + 0.5f);
            int minHeight = (int) (100 * density + 0.5f);

            width = Math.max(
                    Math.min(minWidth, maxWidth),
                    Math.min(width, maxWidth));

            height = Math.max(
                    Math.min(minHeight, maxHeight),
                    Math.min(height, maxHeight));

            params.width = width;
            params.height = height;

            mWindowManager.updateViewLayout(rl, params);

        } catch (RuntimeException e) {
            Log.e("FloatingView", "Unable to resize floating window", e);
        }
    }

    @Override
    public void resultReturned(int requestCode, int resultCode, Intent data) {

        if (requestCode == this.requestCode) {
                 
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                    && Settings.canDrawOverlays(context)) {
                showFloatView();
            }
        }
    }

    private boolean checkDrawOverlayPermission(boolean request) {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !Settings.canDrawOverlays(context)) {

            if (request) {
                Intent intent = new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + context.getPackageName()));

                if (this.requestCode == 0 && form != null) {
    this.requestCode = form.registerForActivityResult(this);
}

if (form != null) {
    form.startActivityForResult(intent, this.requestCode);
} else if (activity != null) {
    activity.startActivityForResult(intent, this.requestCode);
}
                    
            }

            return false;
        }

        return true;
    }

    private void showFloatView() {

        if (activity == null || rl == null || params == null
                || mIsFloatViewShowing) {
            return;
        }

        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {

                if (activity == null || activity.isFinishing() || rl == null
                        || params == null || mIsFloatViewShowing) {
                    return;
                }

                mWindowManager = (WindowManager) activity.getSystemService(WINDOW_SERVICE);

                if (mWindowManager == null) {
                    return;
                }

                try {
                    rl.clearFocus();
                    mWindowManager.addView(rl, params);
                    mIsFloatViewShowing = true;

                } catch (RuntimeException e) {
                    mIsFloatViewShowing = false;
                    Log.e("FloatingView", "Unable to show floating window", e);
                }
            }
        });
    }

    private void dismissFloatView() {

        if (activity == null) {
            return;
        }

        Runnable dismissTask = new Runnable() {
            @Override
            public void run() {

                if (mWindowManager != null && rl != null && mIsFloatViewShowing) {
                    try {
                        mWindowManager.removeViewImmediate(rl);
                    } catch (RuntimeException e) {
                        Log.e("FloatingView", "Unable to dismiss floating window", e);
                    }
                }

                mIsFloatViewShowing = false;
            }
        };

        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            dismissTask.run();
        } else {
            activity.runOnUiThread(dismissTask);
        }
    }

    private float getPinchDistance(MotionEvent event) {

        if (event == null || event.getPointerCount() < 2) {
            return 0f;
        }

        float x = event.getX(0) - event.getX(1);
        float y = event.getY(0) - event.getY(1);

        return (float) Math.sqrt(x * x + y * y);
    }

    private void floatViewHV(int positionX, int positionY) {        // Close any previous floating window before creating a new one.
        dismissFloatView();

        rl = new RelativeLayout(context);

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = positionX;
        params.y = positionY;

        View view;

        if (viewHV instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) viewHV;
            view = group.getChildCount() > 0 ? group.getChildAt(0) : viewHV;
        } else {
            view = viewHV;
        }

        view.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                ClickView();
            }
        });

        view.setOnTouchListener(new OnTouchListener() {

            @Override
            public boolean onTouch(View v, MotionEvent event) {

                int action = event.getActionMasked();

                switch (action) {

                    case MotionEvent.ACTION_DOWN:

                        mInitialPinchDistance = 0f;

                        mTouchMoved = false;
                        mWasPinching = false;
                        mTouchActive = true;

                        mFloatViewLastX = (int) event.getRawX();
                        mFloatViewLastY = (int) event.getRawY();

                        mFloatViewFirstX = mFloatViewLastX;
                        mFloatViewFirstY = mFloatViewLastY;

                        return true;

                    case MotionEvent.ACTION_POINTER_DOWN:

                        if (event.getPointerCount() >= 2
                                && mWindowManager != null
                                && rl != null
                                && params != null) {

                            mInitialPinchDistance = getPinchDistance(event);

                            mInitialWindowWidth = rl.getWidth();
                            mInitialWindowHeight = rl.getHeight();

                            if (params.width > 0) {
                                mInitialWindowWidth = params.width;
                            }

                            if (params.height > 0) {
                                mInitialWindowHeight = params.height;
                            }

                            if (mInitialWindowWidth <= 0) {
                                mInitialWindowWidth = v.getWidth();
                            }

                            if (mInitialWindowHeight <= 0) {
                                mInitialWindowHeight = v.getHeight();
                            }

                            mTouchMoved = true;
                            mWasPinching = true;
                        }

                        return true;

                    case MotionEvent.ACTION_MOVE:

                        if (event.getPointerCount() >= 2
                                && mInitialPinchDistance > 0f) {

                            float currentDistance = getPinchDistance(event);

                            if (currentDistance > 0f) {

                                float scale =
                                        currentDistance / mInitialPinchDistance;

                                int newWidth =
                                        (int) (mInitialWindowWidth * scale);

                                int newHeight =
                                        (int) (mInitialWindowHeight * scale);

                                SetFloatingViewSize(newWidth, newHeight);
                            }

                            mTouchMoved = true;

                        } else if (event.getPointerCount() == 1
                                && mInitialPinchDistance == 0f) {

                            int currentX = (int) event.getRawX();
                            int currentY = (int) event.getRawY();

                            int totalDeltaX =
                                    currentX - mFloatViewFirstX;

                            int totalDeltaY =
                                    currentY - mFloatViewFirstY;

                            int deltaX =
                                    currentX - mFloatViewLastX;

                            int deltaY =
                                    currentY - mFloatViewLastY;

                            mFloatViewLastX = currentX;
                            mFloatViewLastY = currentY;

                            if (Math.abs(totalDeltaX) >= 5
                                    || Math.abs(totalDeltaY) >= 5) {

                                mTouchMoved = true;

                                if (params != null) {

                                    params.x += deltaX;
                                    params.y += deltaY;

                                    if (mWindowManager != null
                                            && rl != null
                                            && mIsFloatViewShowing) {

                                        try {
                                            PositionMoved(params.x, params.y);

                                            mWindowManager.updateViewLayout(
                                                    rl, params);

                                        } catch (RuntimeException e) {
                                            Log.e(
                                                    "FloatingView",
                                                    "Unable to drag floating window",
                                                    e);
                                        }
                                    }
                                }
                            }

                        } else {
                            mTouchMoved = true;
                        }

                        return true;

                    case MotionEvent.ACTION_POINTER_UP:

                        mInitialPinchDistance = 0f;
                        mTouchMoved = true;

                        if (event.getPointerCount() > 1) {

                            int liftedIndex = event.getActionIndex();

                            int remainingIndex =
                                    liftedIndex == 0 ? 1 : 0;

                            int[] location = new int[2];
                            v.getLocationOnScreen(location);

                            mFloatViewLastX =
                                    location[0]
                                    + (int) event.getX(remainingIndex);

                            mFloatViewLastY =
                                    location[1]
                                    + (int) event.getY(remainingIndex);

                            mFloatViewFirstX = mFloatViewLastX;
                            mFloatViewFirstY = mFloatViewLastY;
                        }

                        return true;

                    case MotionEvent.ACTION_UP:

                        mInitialPinchDistance = 0f;

                        if (mTouchActive
                                && clickable
                                && !mTouchMoved
                                && !mWasPinching) {

                            v.performClick();
                        }

                        mTouchActive = false;
                        mTouchMoved = false;
                        mWasPinching = false;

                        return true;

                    case MotionEvent.ACTION_CANCEL:

                        mInitialPinchDistance = 0f;
                        mTouchActive = false;
                        mTouchMoved = false;
                        mWasPinching = false;

                        return true;

                    default:
                        return true;
                }
            }
        });

        if (viewHV.getParent() != null) {

            viewParent = (ViewGroup) viewHV.getParent();

            indexChild = viewParent.indexOfChild(viewHV);

            viewParent.removeView(viewHV);
        }

        rl.addView(
                viewHV,
                new RelativeLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void overlapView(
            AndroidViewComponent mainComponent,
            AndroidViewComponent childComponent,
            YailList margins,
            int gravity) {

        if (mainComponent == null || childComponent == null
                || margins == null) {
            return;
        }

        View mainView = mainComponent.getView();

        if (!(mainView instanceof FrameLayout)) {
            Log.e(
                    "FloatingView",
                    "Main component must use a FrameLayout.");
            return;
        }

        View viewChild = childComponent.getView();

        if (viewChild == null) {
            return;
        }

        String[] m = margins.toStringArray();

        int left = 0;
        int top = 0;
        int right = 0;
        int bottom = 0;

        try {
            left = m.length > 0 ? Integer.parseInt(m[0]) : 0;
            top = m.length > 1 ? Integer.parseInt(m[1]) : 0;
            right = m.length > 2 ? Integer.parseInt(m[2]) : 0;
            bottom = m.length > 3 ? Integer.parseInt(m[3]) : 0;

        } catch (NumberFormatException e) {
            Log.e("FloatingView", "Invalid overlap margins", e);
            return;
        }

        if (gravity == 0) {
            gravity = Gravity.TOP | Gravity.LEFT;
        } else if (gravity == 1) {
            gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        } else if (gravity == 2) {
            gravity = Gravity.TOP | Gravity.RIGHT;
        } else if (gravity == 3) {
            gravity = Gravity.CENTER_VERTICAL | Gravity.LEFT;
        } else if (gravity == 4) {
            gravity = Gravity.CENTER;
        } else if (gravity == 5) {
            gravity = Gravity.CENTER_VERTICAL | Gravity.RIGHT;
        } else if (gravity == 6) {
            gravity = Gravity.BOTTOM | Gravity.LEFT;
        } else if (gravity == 7) {
            gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        } else if (gravity == 8) {
            gravity = Gravity.BOTTOM | Gravity.RIGHT;
        } else {
            gravity = Gravity.TOP | Gravity.LEFT;
        }

        FrameLayout child = new FrameLayout(context);

        FrameLayout.LayoutParams childParams =
                new FrameLayout.LayoutParams(
                        LayoutParams.WRAP_CONTENT,
                        LayoutParams.WRAP_CONTENT);

        childParams.gravity = gravity;

        childParams.setMargins(left, top, right, bottom);

        child.setLayoutParams(childParams);

        if (viewChild.getParent() != null) {
            ((ViewGroup) viewChild.getParent()).removeView(viewChild);
        }

        child.addView(viewChild);

        ((FrameLayout) mainView).addView(child);
    }

    @Override
    public void onDestroy() {

        if (mWindowManager != null && rl != null && mIsFloatViewShowing) {
            try {
                mWindowManager.removeViewImmediate(rl);
            } catch (RuntimeException e) {
                Log.e(
                        "FloatingView",
                        "Unable to remove floating view during destroy",
                        e);
            }
        }

        mIsFloatViewShowing = false;
        mInitialPinchDistance = 0f;

        mTouchActive = false;
        mTouchMoved = false;
        mWasPinching = false;

        rl = null;
        mWindowManager = null;
    }
                            }

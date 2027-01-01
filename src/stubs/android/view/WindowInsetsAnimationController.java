package android.view;

import android.graphics.Insets;

public interface WindowInsetsAnimationController {
    Insets getHiddenStateInsets();
    Insets getShownStateInsets();
    void setInsetsAndAlpha(Insets insets, float alpha, float fraction);
    void finish(boolean shown);
    boolean isCancelled();
}

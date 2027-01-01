package android.view;

import android.os.CancellationSignal;
import android.view.animation.Interpolator;

public interface WindowInsetsController {
    void controlWindowInsetsAnimation(int types, long durationMillis, Interpolator interpolator,
                                      CancellationSignal signal, WindowInsetsAnimationControlListener listener);
}

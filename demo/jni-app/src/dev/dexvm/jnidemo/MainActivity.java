package dev.dexvm.jnidemo;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** A screen whose text comes from C code (jni/native-lib.c), compiled for ARM64. */
public class MainActivity extends Activity {
    static { System.loadLibrary("native-lib"); }

    static native String hello();
    static native String fibonacci(int n);   // "fib(n) = ...", computed and formatted in C

    private int n = 10;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        ((TextView) findViewById(R.id.title)).setText(hello());
        final TextView result = (TextView) findViewById(R.id.result);
        result.setText(fibonacci(n));
        findViewById(R.id.next).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                n = n >= 90 ? 10 : n + 10;   // fib(93) is the largest that fits in 64 bits
                result.setText(fibonacci(n));
            }
        });
    }
}

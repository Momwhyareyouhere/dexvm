package android.view;

import android.os.Parcel;
import android.os.Parcelable;

public abstract class AbsSavedState implements Parcelable {
    public static final AbsSavedState EMPTY_STATE = new AbsSavedState() { };
    private final Parcelable superState;

    private AbsSavedState() { superState = null; }

    protected AbsSavedState(Parcelable superState) {
        if (superState == null) throw new IllegalArgumentException("superState must not be null");
        this.superState = superState != EMPTY_STATE ? superState : null;
    }

    protected AbsSavedState(Parcel source) {
        Parcelable s = source.readParcelable(null);
        superState = s != null ? s : EMPTY_STATE;
    }

    public final Parcelable getSuperState() { return superState; }
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel dest, int flags) { dest.writeParcelable(superState, flags); }
}

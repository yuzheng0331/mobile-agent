package defpackage;

/* JADX INFO: loaded from: assets/cp.dat */
public abstract class C0 {
    public static final E0 a;
    public static final F0 b;

    static {
        E0 e0 = new E0();
        e0.c = -1;
        a = e0;
        F0 f0 = new F0();
        f0.c = -1;
        b = f0;
    }

    public static E0 a(C0018h c0018h) {
        if (c0018h.b < 1) {
            return a;
        }
        E0 e0 = new E0(c0018h);
        e0.c = -1;
        return e0;
    }
}

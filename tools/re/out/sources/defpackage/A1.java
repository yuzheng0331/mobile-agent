package defpackage;

/* JADX INFO: loaded from: assets/cp.dat */
public final class A1 {
    public X a;
    public C0028m b;
    public E c;
    public B1 d;
    public y1 e;
    public y1 f;
    public B1 g;
    public v1 h;
    public P0 i;
    public boolean j;

    public final w1 a() {
        if (this.b == null || this.c == null || this.d == null || this.e == null || this.f == null || ((this.g == null && !this.j) || this.h == null)) {
            throw new IllegalStateException("not all mandatory fields set in V3 TBScertificate generator");
        }
        C0018h c0018h = new C0018h(10);
        c0018h.a(this.a);
        c0018h.a(this.b);
        c0018h.a(this.c);
        c0018h.a(this.d);
        C0018h c0018h2 = new C0018h(2);
        c0018h2.a(this.e);
        c0018h2.a(this.f);
        C0038r0 c0038r0 = new C0038r0(c0018h2);
        c0038r0.c = -1;
        c0018h.a(c0038r0);
        InterfaceC0016g c0038r1 = this.g;
        if (c0038r1 == null) {
            c0038r1 = new C0038r0();
        }
        c0018h.a(c0038r1);
        c0018h.a(this.h);
        P0 p0 = this.i;
        if (p0 != null) {
            c0018h.a(new X(true, 3, (InterfaceC0016g) p0, 1));
        }
        C0038r0 c0038r2 = new C0038r0(c0018h);
        c0038r2.c = -1;
        return w1.i(c0038r2);
    }
}

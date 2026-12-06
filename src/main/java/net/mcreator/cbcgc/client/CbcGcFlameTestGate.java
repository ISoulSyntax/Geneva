package net.mcreator.cbcgc.client;

import java.util.Objects;

/** Equip-edge gate; postponing does not nag again until re-equip or a different pack. */
public final class CbcGcFlameTestGate {
    private String profile;
    private boolean wasHolding;
    public boolean offer(String current,boolean holding,boolean ready,boolean confirmed) {
        if(!Objects.equals(profile,current)) { profile=current; wasHolding=false; }
        if(!ready) return false;
        boolean open=holding && !wasHolding && !confirmed;
        wasHolding=holding;
        return open;
    }
    public void consume(String current,boolean holding) { profile=current; wasHolding=holding; }
    public void reset() { profile=null; wasHolding=false; }
}

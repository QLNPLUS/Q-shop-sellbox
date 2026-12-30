package com.qshop.sellbox;
import java.util.UUID;
public final class SellBoxDomainProbe {
  static class Wallet implements SellBoxCredit.Wallet {
    double value=20;
    boolean approve;
    public double balance() { return value; }
    public double deposit(double amount) { if (approve) value += amount; return value; }
    public double restore(double balance) { return value=balance; }
  }
  public static void main(String[] args) {
    Wallet wallet=new Wallet();
    if (SellBoxCredit.settle(wallet,3,2).status()!=SellBoxCredit.Status.REJECTED || wallet.value!=20)
      throw new AssertionError("denial");
    wallet.approve=true;
    if (SellBoxCredit.settle(wallet,3,2).status()!=SellBoxCredit.Status.CREDITED || wallet.value!=23)
      throw new AssertionError("success");
    if (Double.isFinite(SellBoxCredit.exactSum(0,.001,2))) throw new AssertionError("precision");
    UUID owner=new UUID(1L, 2L), guest=new UUID(3L, 4L);
    if (SellBoxPolicy.mayEdit(false,owner,guest) || !SellBoxPolicy.mayEdit(true,owner,guest)
        || SellBoxPolicy.mayOpen(true,owner,guest) || !SellBoxPolicy.mayOpen(false,owner,guest)
        || !SellBoxPolicy.matchesItem("*","minecraft:oak_log")
        || SellBoxPolicy.matchesItem("minecraft:birch_log","minecraft:oak_log")
        || SellBoxPolicy.compareRule(true,true,0,false,16)<=0)
      throw new AssertionError("rules");
    for(int i=1;i<=42;i++){
      SellInterval.Editor e=new SellInterval.Editor(i);
      for(int j=0;j<5;j++) { e.cycle(); if(e.ticks()!=i) throw new AssertionError("interval "+i); }
    }
    System.out.println("SELLBOX_COMMON JAVA17 PASS exact credit/denial/rounding, owner/filter, 210 unit transitions");
  }
}
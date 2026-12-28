package com.qshop.sellbox.client;

/** Both real sale menus have 27 storage slots and 36 player slots. */
public final class SellBoxHostTopology{
    private SellBoxHostTopology(){}
    public static int[] small(){
        int[] receipt=new int[67];receipt[0]=1;receipt[1]=9;receipt[2]=3;receipt[3]=27;
        for(int i=0;i<63;i++)receipt[4+i]=i;
        return receipt;
    }
}

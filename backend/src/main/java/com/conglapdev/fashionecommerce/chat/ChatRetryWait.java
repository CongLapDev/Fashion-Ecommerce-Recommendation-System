package com.conglapdev.fashionecommerce.chat;

import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;

/** One short admission wait; never sleeps through cancellation or a provider deadline. */
final class ChatRetryWait {
    static final String BUDGET_KEY="_admissionWaitBudget";
    static final class Budget {
        private final java.util.concurrent.atomic.AtomicBoolean used=new java.util.concurrent.atomic.AtomicBoolean();
        boolean take(){return used.compareAndSet(false,true);}
    }
    static boolean eligible(Duration delay,long deadline) {
        return delay!=null&&!delay.isNegative()&&!delay.isZero()&&delay.compareTo(Duration.ofSeconds(8))<=0
                &&deadline-System.nanoTime()>delay.toNanos()+Duration.ofSeconds(3).toNanos();
    }
    static boolean await(Duration delay,long deadline,BooleanSupplier cancelled) {
        if(!eligible(delay,deadline))return false;
        long until=System.nanoTime()+delay.toNanos();
        while(true) {
            if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new CancellationException();
            long left=until-System.nanoTime();if(left<=0)return true;
            if(System.nanoTime()>=deadline)throw new ChatProviderException(408,ChatProviderException.Category.TIMEOUT,null);
            try {Thread.sleep(Math.min(100,Math.max(1,left/1_000_000)));}
            catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new CancellationException();}
        }
    }
}

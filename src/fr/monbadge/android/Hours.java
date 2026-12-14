package fr.monbadge.android;

import java.time.*;

/** Local wall-clock schedule, inclusive start, exclusive end. Day bit 0 is Monday. */
final class Hours {
    final int days,start,end;
    Hours(int days,int start,int end){
        if(days<1 || days>127 || start<0 || end>1440 || start>=end)throw new IllegalArgumentException("Choisis une heure de fin après le début.");
        this.days=days;this.start=start;this.end=end;
    }
    static final class Window {
        final boolean active;final long until,next;
        Window(boolean active,long until,long next){this.active=active;this.until=until;this.next=next;}
    }
    Window at(Instant instant,ZoneId zone){
        ZonedDateTime now=instant.atZone(zone);long ms=instant.toEpochMilli();long next=Long.MAX_VALUE,until=0;
        for(int i=0;i<9;i++){
            LocalDate date=now.toLocalDate().plusDays(i);
            if((days & (1<<(date.getDayOfWeek().getValue()-1)))==0)continue;
            long a;
            long b=(end==1440?date.plusDays(1).atStartOfDay(zone):date.atTime(end/60,end%60).atZone(zone)).toInstant().toEpochMilli();
            // Resolve local time using zone rules, rather than adding elapsed time across DST.
            a=date.atTime(start/60,start%60).atZone(zone).toInstant().toEpochMilli();
            if(ms>=a && ms<b){until=b;next=Math.min(next,b);}
            if(a>ms)next=Math.min(next,a);
        }
        return new Window(until>0,until,next);
    }
    static String time(int minutes){return String.format(java.util.Locale.FRANCE,"%02d:%02d",minutes/60,minutes%60);}
}

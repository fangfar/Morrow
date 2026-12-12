package cn.courselens;

import java.time.*;
import java.util.regex.*;
import java.util.*;
import java.time.format.DateTimeFormatter;
import cn.courselens.ChaoxingClient.Work;

final class TaskDeadline {
 private static final Pattern DATE=Pattern.compile("^(\\d{4})[-/.年](\\d{1,2})[-/.月](\\d{1,2})日?\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?$");
 private static final Pattern PARTIAL = Pattern.compile("^(\\d{1,2})[-/.月](\\d{1,2})日?\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?$");
 private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.ROOT);
 private TaskDeadline(){}
 static LocalDateTime parse(String value){
  Matcher m=DATE.matcher(value.trim());if(!m.matches())return null;
  try{return LocalDateTime.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),Integer.parseInt(m.group(4)),Integer.parseInt(m.group(5)),m.group(6)==null?0:Integer.parseInt(m.group(6)));}catch(DateTimeException e){return null;}
 }
 record Timing(String display, LocalDateTime due) {
  boolean known() { return !display.equals("截止时间未知") && !display.equals("未提供截止时间"); }
 }
 private static final Timing UNKNOWN = new Timing("截止时间未知", null);
 private static final Timing MISSING = new Timing("未提供截止时间", null);

 static Timing resolve(String value, LocalDateTime now) {
  if (value.equals("未提供截止时间")) return MISSING;
  if (value.equals("截止时间未知")) return UNKNOWN;
  LocalDateTime full = parse(value);
  if (full != null) return new Timing(DISPLAY.format(full), full);
  Matcher partial = PARTIAL.matcher(value.trim());
  if (!partial.matches()) return UNKNOWN;
  try {
   MonthDay day = MonthDay.of(Integer.parseInt(partial.group(1)), Integer.parseInt(partial.group(2)));
   LocalTime time = LocalTime.of(Integer.parseInt(partial.group(3)), Integer.parseInt(partial.group(4)),
     partial.group(5) == null ? 0 : Integer.parseInt(partial.group(5)));
   // A yearless Feb 29 remains displayable even when there is no countdown this year.
   LocalDateTime displayDate = day.atYear(2000).atTime(time);
   LocalDateTime due = day.isValidYear(now.getYear()) ? displayDate.withYear(now.getYear()).withSecond(0) : null;
   return new Timing(DISPLAY.format(displayDate), due);
  } catch (DateTimeException invalid) {
   return UNKNOWN;
  }
 }

 record Entry(Work work, Timing timing) {}

 static List<Entry> sorted(List<Work> source, LocalDateTime now) {
  List<Entry> entries = new ArrayList<>(source.size());
  for (Work work : source) entries.add(new Entry(work, resolve(work.deadline, now)));
  entries.sort(Comparator.comparing(entry -> entry.timing().due(), Comparator.nullsLast(Comparator.naturalOrder())));
  return entries;
 }
 static String countdown(LocalDateTime due,LocalDateTime now){
  long minutes=Duration.between(now,due).toMinutes();if(minutes<60)return relative(due,now);long hours=minutes/60;return hours>=24?"还剩 "+hours/24+" 天 "+hours%24+" 小时":"还剩 "+hours+" 小时";
 }
 static String relative(LocalDateTime due,LocalDateTime now){
  if(due==null)return "截止时间未知";
  long seconds=Duration.between(now,due).getSeconds();if(seconds==0)return "现在截止";
  long minutes=Math.max(1,(Math.abs(seconds)+59)/60);
  String amount=minutes>=1440?((minutes+1439)/1440)+" 天":minutes>=60?((minutes+59)/60)+" 小时":minutes+" 分钟";
  return (seconds<0?"已过期 ":"还剩 ")+amount;
 }
}

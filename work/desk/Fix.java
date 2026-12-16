package local.ts18.desk;
final class Fix {
 static boolean timely(long now,long sample){return sample>=0&&now>=sample&&now-sample<=4500;}
 static Integer speed(float metres,float accuracy,float error){
  if(!Float.isFinite(metres)||metres<0||metres>100||!(accuracy>=0&&accuracy<=35)||!(error>=0&&error<3))return null;
  return metres<.75f?0:Math.round(metres*3.6f);
 }
 static float heading(float old,float next,float metres,float error){
  return next>=0&&next<360&&metres>1.6f&&error>=0&&error<45?next:old;
 }
}

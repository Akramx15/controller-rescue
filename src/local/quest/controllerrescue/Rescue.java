package local.quest.controllerrescue;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import local.quest.controllerpowerhook.PowerPolicy;
final class Rescue {
    static final String NONCE=java.util.UUID.randomUUID().toString();
    static boolean checking=false;
    static boolean busy=false;
    static final long COOLDOWN=120000;
    static final int CAP=1048576;
    static final long INITIAL_POLL_DELAY_MS=3500;
    static final long POLL_INTERVAL_MS=2500;
    static final long POLL_BUDGET_MS=12000;
    static final int MAX_POLL_ATTEMPTS=4;
    static synchronized boolean start(Context context,String source,Runnable completion){
        Context c=context.getApplicationContext();
        long now=System.currentTimeMillis(),last=c.getSharedPreferences("prefs",0).getLong("last",0);
        if(busy||checking){
            message(c,"A controller operation is already running.");
            return false;
        }
        if(last>0&&(now<last||now-last<COOLDOWN)){
            message(c,"Cooldown until " + (last + COOLDOWN));
            return false;
        }
        busy=true;
        c.getSharedPreferences("prefs",0).edit().putString("activeNonce",NONCE).putString("phase","preflight checks").putLong("phaseTime",now).putLong("runTime",now).commit();
        message(c,"Checking root and sensor service…");
        new Thread(()->{
            File dir=null;
            String outcome="Repair failed.";
            try{
                File root=new File(c.getFilesDir(),"runs");
                root.mkdirs();
                File[] old=root.listFiles();
                if(old!=null){
                    Arrays.sort(old,Comparator.comparing(File::getName));
                    for(int i=0;
                    i<=old.length-10;
                    i++)remove(old[i]);
                }
                dir=new File(root,String.valueOf(now));
                if(!dir.mkdirs())throw new IOException("Cannot create private diagnostic directory");
                PowerPolicy.SupportTier tier=PowerPolicy.tier(Build.VERSION.SDK_INT,Build.VERSION.INCREMENTAL,Build.MODEL,Build.MANUFACTURER,Build.BRAND);
                boolean deviceSupported=tier!=PowerPolicy.SupportTier.UNSUPPORTED;
                save(dir,"run.txt","start="+new Date()+"\nsource="+source+"\nmodel="+Build.MODEL+"\nsdk="+Build.VERSION.SDK_INT+"\nbuild="+Build.VERSION.INCREMENTAL+"\ntier="+tier+"\n");
                if(!deviceSupported)throw new IOException("Repair stopped: this device/OS is not a supported Quest headset.");
                Result probe=run(dir,"01-preflight",RescueProbe.PROBE_CMD);
                RescueProbe.Snapshot snap=RescueProbe.parseProbe(probe.text);
                recordRootState(c,snap.isRoot);
                if(probe.exit!=0&&!snap.isRoot){
                    throw new IOException("Root unavailable or not granted. The same HAL repair requires root. Manual computer fallback: adb reboot (not run by this app).");
                }
                String blocked=RescueProbe.preflightBlockReason(deviceSupported,snap);
                if(blocked!=null)throw new IOException(blocked);
                int target=RescueProbe.recoveryTarget(snap);
                c.getSharedPreferences("prefs",0).edit().putLong("last",System.currentTimeMillis()).commit();
                phase(c,"restart request about to execute");
                message(c,"Restarting sensor service. Tracking may briefly stop.");
                Result restart=run(dir,"02-restart","setprop ctl.restart "+RescueProbe.SENSOR_SERVICE);
                if(restart.exit!=0)throw new IOException("Restart request failed; inspect private logs.");
                long restartDone=SystemClock.elapsedRealtime();
                phase(c,"restart command returned; waiting for tracking recovery");
                Thread.sleep(INITIAL_POLL_DELAY_MS);
                phase(c,"verifying controller connections");
                boolean recovered=false;
                for(int attempt=1;attempt<=MAX_POLL_ATTEMPTS;attempt++){
                    Result check=run(dir,"03-verify-"+attempt,RescueProbe.VERIFY_CMD);
                    RescueProbe.Snapshot after=RescueProbe.parseVerify(check.text);
                    if(RescueProbe.isRecovered(after,target)){
                        recovered=true;
                        break;
                    }
                    if(attempt==MAX_POLL_ATTEMPTS||SystemClock.elapsedRealtime()-restartDone+POLL_INTERVAL_MS>POLL_BUDGET_MS)break;
                    Thread.sleep(POLL_INTERVAL_MS);
                }
                if(recovered){
                    outcome=target==1?"Sensor service running; paired controller reports connected. This is a snapshot, not a lasting-fix guarantee.":"Sensor service running; both controllers report connected. This is a snapshot, not a lasting-fix guarantee.";
                }else{
                    outcome="Partial recovery: could not confirm the running sensor service and two active controllers. Press normal controller buttons and check again; do not repeatedly restart.";
                }
            }
            catch(Exception e){
                outcome=e.getMessage()==null?e.toString():e.getMessage();
                if(outcome.contains("Root unavailable")||outcome.contains("Cannot run program"))recordRootState(c,false);
            }
            finally{
                if(dir!=null)try{
                    save(dir,"result.txt","end="+new Date()+"\n"+outcome);
                }
                catch(IOException ignored){
                }
                c.getSharedPreferences("prefs",0).edit().remove("activeNonce").putString("status",outcome).commit();
                message(c,outcome);
                synchronized(Rescue.class){
                    busy=false;
                    completion.run();
                }
            }
        }
        ,"controller-rescue").start();
        return true;
    }
    static void phase(Context c,String phase){
        c.getSharedPreferences("prefs",0).edit().putString("phase",phase).putLong("phaseTime",System.currentTimeMillis()).commit();
    }
    static synchronized void recoverInterrupted(Context c){
        android.content.SharedPreferences p=c.getSharedPreferences("prefs",0);
        String old=p.getString("activeNonce",null);
        if(RunPolicy.interrupted(old,NONCE,busy)){
            String outcome=RunPolicy.interruption(p.getString("phase","unknown phase"));
            long time=p.getLong("runTime",0);
            File dir=new File(new File(c.getFilesDir(),"runs"),String.valueOf(time));
            if(dir.isDirectory())try{
                save(dir,"interrupted.txt","detected="+new Date()+"\nphaseTime="+p.getLong("phaseTime",0)+"\n"+outcome);
            }
            catch(IOException ignored){
            }
            p.edit().remove("activeNonce").putString("status",outcome).commit();
        }
    }
    static synchronized void checkStatus(Context context){
        Context c=context.getApplicationContext();
        if(busy||checking){
            message(c,"A controller operation is already running.");
            return;
        }
        checking=true;
        message(c,"Checking controller status (read only)…");
        new Thread(()->{
            String outcome;
            try{
                File dir=new File(c.getFilesDir(),"status-check");
                dir.mkdirs();
                Result probe=run(dir,"status-probe",RescueProbe.PROBE_CMD);
                RescueProbe.Snapshot snap=RescueProbe.parseProbe(probe.text);
                recordRootState(c,snap.isRoot);
                if(!snap.isRoot)throw new IOException("Root unavailable: cannot read controller diagnostics. No repair attempted.");
                String svcState=snap.sensorServiceState.isEmpty()?"unavailable":snap.sensorServiceState;
                String active=snap.hasControllerGlue?String.valueOf(snap.connectedControllers):"unknown";
                outcome="Read-only status: service="+svcState+"; active controllers="+active+"; headset="+snap.powerState+". No restart requested.";
            }
            catch(Exception e){
                String msg=e.getMessage()==null?e.toString():e.getMessage();
                if(msg.contains("Root unavailable")||msg.contains("Cannot run program"))recordRootState(c,false);
                outcome="Status check unavailable: "+msg+". No restart requested.";
            }
            finally{
                synchronized(Rescue.class){
                    checking=false;
                }
            }
            message(c,outcome);
        }
        ,"controller-status-check").start();
    }
    static class Result{
        int exit;
        String text;
        Result(int e,String t){
            exit=e;
            text=t;
        }
    }
    static Result run(File dir,String name,String command)throws Exception{
        long start=System.currentTimeMillis();
        Process p=new ProcessBuilder("su","-c",command).start();
        ByteArrayOutputStream out=new ByteArrayOutputStream(),err=new ByteArrayOutputStream();
        Thread a=drain(p.getInputStream(),out),b=drain(p.getErrorStream(),err);
        boolean done=p.waitFor(20,TimeUnit.SECONDS);
        if(!done)p.destroyForcibly();
        a.join(1500);
        b.join(1500);
        String stdout;
        String stderr;
        synchronized(out){
            stdout=out.toString("UTF-8");
        }
        synchronized(err){
            stderr=err.toString("UTF-8");
        }
        save(dir,name+".stdout",stdout);
        save(dir,name+".stderr",stderr);
        save(dir,name+".meta","start="+start+"\nend="+System.currentTimeMillis()+"\ncommand=su -c "+command+"\nexit="+(done?p.exitValue():"timeout")+"\noutput_cap_bytes="+CAP);
        if(!done)throw new IOException("Root command timed out; no further commands were run.");
        return new Result(p.exitValue(),stdout);
    }
    static Thread drain(InputStream in,ByteArrayOutputStream out){
        Thread t=new Thread(()->{
            try{
                byte[] buf=new byte[8192];
                int n;
                while((n=in.read(buf))>=0){
                    synchronized(out){
                        int keep=Math.min(n,CAP-out.size());
                        if(keep>0)out.write(buf,0,keep);
                    }
                }
            }
            catch(IOException ignored){
            }
            finally{
                try{
                    in.close();
                }
                catch(IOException ignored){
                }
            }
        }
        );
        t.setDaemon(true);
        t.start();
        return t;
    }
    static void save(File dir,String name,String text)throws IOException{
        try(FileOutputStream f=new FileOutputStream(new File(dir,name))){
            f.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
    static void remove(File f){
        File[] children=f.listFiles();
        if(children!=null)for(File child:children)remove(child);
        f.delete();
    }
    static void recordRootState(Context context,boolean granted){
        context.getApplicationContext().getSharedPreferences("prefs",0).edit().putString("rootState",granted?"granted":"denied").apply();
    }
    static void message(Context c,String text){
        c.getSharedPreferences("prefs",0).edit().putString("status",text).apply();
        new Handler(Looper.getMainLooper()).post(()->Toast.makeText(c,UiStatus.friendly(text),Toast.LENGTH_LONG).show());
    }
}

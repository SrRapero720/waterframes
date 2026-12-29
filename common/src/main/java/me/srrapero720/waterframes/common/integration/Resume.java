package me.srrapero720.waterframes.common.integration;
import org.watermedia.integration.peer.PeerShare; import java.nio.charset.StandardCharsets;
import java.util.*; import net.minecraft.nbt.CompoundTag; import me.srrapero720.waterframes.common.block.entity.DisplayTile; import org.watermedia.api.player.*;
public final class Resume {
 record Saved(String key,long time,long duration){} static final class State {final LinkedHashMap<String,Saved> saved=new LinkedHashMap<>(16,.75f,true); int ticks; long retry;}
 private static final Map<DisplayTile,State> states=Collections.synchronizedMap(new WeakHashMap<>());
 private static State state(DisplayTile t){return states.computeIfAbsent(t,k->new State());}
 private static String key(DisplayTile t){return t.data.getUrl();}
 private static String url(String k){if(k==null)return null;int i=k.lastIndexOf('#');return i<0?k:k.substring(0,i);}
 private static boolean peer(DisplayTile t){return PeerShare.isPeer(t.data.getUrl());}
 private static void store(State s,Saved v){s.saved.put(v.key,v);while(s.saved.size()>64)s.saved.remove(s.saved.keySet().iterator().next());}
 private static boolean capture(DisplayTile t,ServerMediaPlayer p,String k){String u=url(k);if(!t.isServer()||u==null||u.isEmpty()||u.length()>4096||p==null||p.live()||p.duration()<=0)return false; State s=state(t); Saved old=s.saved.get(u); Saved v=new Saved(u,Math.max(0,Math.min(p.time(),p.duration())),p.duration());store(s,v);return !v.equals(old);}
 public static void tick(DisplayTile t,ServerMediaPlayer p,String k){if(!t.isServer())return; State s=state(t); if(++s.ticks>=100){s.ticks=0;if(capture(t,p,k))t.setChanged();}}
 public static void drop(DisplayTile t,ServerMediaPlayer p,String k){if(capture(t,p,k))t.setChanged();}
 public static void write(DisplayTile t,ServerMediaPlayer p,String k,CompoundTag tag){if(!t.isServer())return;capture(t,p,k);StringBuilder out=new StringBuilder();for(Saved v:state(t).saved.values()){String line=Base64.getUrlEncoder().encodeToString(v.key.getBytes(StandardCharsets.UTF_8))+","+v.time+","+v.duration+"\n";if(out.length()+line.length()>60000)break;out.append(line);}tag.putString("waterpeer_playlist_resume",out.toString());}
 public static void read(DisplayTile t,CompoundTag tag){if(t.isClient())return;State s=state(t);s.saved.clear();String raw=tag.getString("waterpeer_playlist_resume");if(raw.length()<=60000)for(String line:raw.split("\n")){try{String[] a=line.split(",",3);String u=new String(Base64.getUrlDecoder().decode(a[0]),StandardCharsets.UTF_8);long m=Long.parseLong(a[1]),d=Long.parseLong(a[2]);if(!u.isEmpty()&&u.length()<=4096&&d>0&&m>=0&&m<=d)store(s,new Saved(u,m,d));}catch(RuntimeException ignored){}}String k=url(tag.getString("waterpeer_resume_key"));long d=tag.getLong("waterpeer_duration_ms"),m=tag.getLong("waterpeer_resume_ms");if(k!=null&&!k.isEmpty()&&d>0&&m>=0&&m<=d&&!s.saved.containsKey(k))store(s,new Saved(k,m,d));}
 public static void restore(DisplayTile t,ServerMediaPlayer p){if(!t.isServer())return;Saved v=state(t).saved.get(key(t));if(v!=null){p.syncDuration(v.duration);p.syncTime(v.time);t.data.paused=true;p.pause(true);t.setChanged();}}
 public static void retry(DisplayTile t,boolean failed){if(!t.isClient()||!t.data.active||!peer(t)||t.mrl==null||!Objects.equals(t.mrlUrl,t.data.getUrl()))return;MRL.Status status=t.mrl.status();MediaPlayer p=t.follower();if(!(status==MRL.Status.ERROR||status==MRL.Status.FORGOTTEN&&failed||status.loaded()&&p!=null&&p.error()))return;State s=state(t);long now=System.nanoTime();if(s.retry!=0&&now-s.retry<10_000_000_000L)return;s.retry=now;t.reload();}
}

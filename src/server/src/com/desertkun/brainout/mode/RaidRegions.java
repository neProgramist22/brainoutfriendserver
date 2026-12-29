package com.desertkun.brainout.mode;

import com.desertkun.brainout.data.ServerFreeplayMap;
import com.desertkun.brainout.data.Map;
import com.desertkun.brainout.data.ServerMap;
import com.desertkun.brainout.data.active.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Index built once per match from the actual shuffled order. End loops have no sector. */
final class RaidRegions {
    static final class Sector {
        final int start, end;
        final String title, file;
        Sector(JSONObject data) {
            start=data.getInt("start");
            end=start+data.getInt("width");
            title=data.getString("title");
            file=data.getString("file");
        }
        boolean mineHotspot() {
            return "maps/fr-part-bunker.map".equals(file) || "maps/fr-part-tunnel.map".equals(file);
        }
        boolean contains(float x) { return x>=start && x<end; }
    }

    static final class Street {
        final ServerMap map;
        final JSONObject settings;
        final List<Sector> sectors=new ArrayList<>();
        final List<ActiveData> protectedSites=new ArrayList<>();
        Street(ServerMap map) {
            this.map=map;
            settings=((ServerFreeplayMap)map).getRaidRegion();
            for(ActiveData a:map.getActives().values()){
                String id=a.getCreator().getID();
                if(a instanceof PortalData || a instanceof SpawnPointData ||
                   id.equals("subpoint") || id.contains("ladder") ||
                   (a instanceof SpriteData && String.valueOf(((SpriteData)a).getSpriteName()).contains("ladder")))
                    protectedSites.add(a);
            }
        }
        int mineCount(int index) {
            Sector here=sectors.get(index);
            if(here.mineHotspot())return 2;
            if("maps/fr-part-tower.map".equals(here.file) || "maps/fr-part-swamp-volga.map".equals(here.file))return 1;
            // Street ends connect through the loop maps, which are not sectors.
            int size=sectors.size();
            return sectors.get((index+size-1)%size).mineHotspot() ||
                sectors.get((index+1)%size).mineHotspot() ? 1 : 0;
        }
        Sector sector(float x) {
            for(Sector s:sectors)if(s.contains(x))return s;
            return null;
        }
        boolean clear(float x,float y) {
            for(ActiveData a:protectedSites) {
                float dx=a.getX()-x,dy=a.getY()-y;
                if(dx*dx+dy*dy<36)return false;
            }
            return true;
        }
        String id(){return map.getDimension();}
    }

    final List<Street> streets=new ArrayList<>();
    final HashMap<String,Street> parent=new HashMap<>();
    final HashMap<String,Sector> rooms=new HashMap<>();
    Street bank;
    void load(){
        streets.clear();parent.clear();rooms.clear();bank=null;
        for(ServerMap map:Map.All(ServerMap.class)){
            if(!(map instanceof ServerFreeplayMap) || ((ServerFreeplayMap)map).getRaidRegion()==null)continue;
            Street street=new Street(map);
            streets.add(street);
            parent.put(street.id(),street);
            JSONArray sections=street.settings.getJSONArray("segments");
            for(int i=0;i<sections.length();i++){
                JSONObject data=sections.getJSONObject(i);
                Sector sector=new Sector(data);
                street.sectors.add(sector);
                JSONArray inside=data.getJSONArray("rooms");
                for(int j=0;j<inside.length();j++){
                    String room=inside.getString(j);
                    parent.put(room,street);
                    rooms.put(room,sector);
                }
            }
            if(map.getActiveForTag_(com.desertkun.brainout.Constants.ActiveTags.PORTAL,
                a->a instanceof PortalData && "door-bank-1".equals(((PortalData)a).getTag()))!=null)
                bank=street;
        }
    }

    // One sector per populated street, then distribute the rest by player count.
    static int[] quotas(int[] players,int[] capacity){
        int[] counts=new int[players.length];
        int left=6;
        for(int i=0;i<players.length && left>0;i++)
            if(players[i]>0 && capacity[i]>0){counts[i]++;left--;}
        if(left==3 && java.util.stream.IntStream.of(players).max().orElse(0)<=2){
            for(int i=0;i<counts.length;i++)if(counts[i]>0 && capacity[i]>1){counts[i]++;left--;}
        }
        while(left>0){
            int best=-1;
            for(int i=0;i<players.length;i++){
                if(players[i]==0 || counts[i]>=capacity[i])continue;
                if(best<0){best=i;continue;}
                int diff=players[i]*counts[best]-players[best]*counts[i];
                if(diff>0 || (diff==0 && players[i]>players[best]))best=i;
            }
            if(best<0)break;
            counts[best]++;left--;
        }
        return counts;
    }
}

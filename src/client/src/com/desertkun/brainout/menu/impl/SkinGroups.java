package com.desertkun.brainout.menu.impl;

import com.badlogic.gdx.utils.ObjectMap;

public class SkinGroups
{
    public static final String ARMY = "КЛАССИКА: АРМИЯ И СПЕЦСЛУЖБЫ";
    public static final String OUTLAWS = "КЛАССИКА: БАНДИТЫ И ВЫЖИВШИЕ";
    public static final String REFS = "ОТСЫЛКИ И ПОП-КУЛЬТУРА";
    public static final String CIVIL = "КЛАССИКА: ГРАЖДАНСКИЕ";
    public static final String HOLIDAY = "ПРАЗДНИЧНЫЕ";
    public static final String OTHER = "ПРОЧЕЕ";

    private static final ObjectMap<String, String> GROUPS = new ObjectMap<>();
    private static final String[] ORDER = {
        ARMY, OUTLAWS, REFS, CIVIL, HOLIDAY, OTHER
    };

    static
    {
        GROUPS.put("sl-skin-green", ARMY);
        GROUPS.put("sl-skin-blue", ARMY);
        GROUPS.put("sl-skin-jacket", CIVIL);
        GROUPS.put("sl-skin-spetsnaz", ARMY);
        GROUPS.put("sl-skin-payday", REFS);
        GROUPS.put("sl-skin-tactical", ARMY);
        GROUPS.put("sl-skin-marauder", OUTLAWS);
        GROUPS.put("sl-skin-boss", OUTLAWS);
        GROUPS.put("sl-skin-vietnam", ARMY);
        GROUPS.put("sl-skin-rebel", OUTLAWS);
        GROUPS.put("sl-skin-skat", OUTLAWS);
        GROUPS.put("sl-skin-usec", ARMY);
        GROUPS.put("sl-skin-vimpel", ARMY);
        GROUPS.put("sl-skin-skull", OUTLAWS);
        GROUPS.put("sl-skin-trooper", ARMY);
        GROUPS.put("sl-skin-riot", OUTLAWS);
        GROUPS.put("sl-skin-grom", ARMY);
        GROUPS.put("sl-skin-alpha", ARMY);
        GROUPS.put("sl-skin-steampunk", REFS);
        GROUPS.put("sl-skin-wolf", ARMY);
        GROUPS.put("sl-skin-devgru", ARMY);
        GROUPS.put("sl-skin-pilot", CIVIL);
        GROUPS.put("sl-skin-pumpkin", HOLIDAY);
        GROUPS.put("sl-skin-omon", ARMY);
        GROUPS.put("sl-skin-hunter", OUTLAWS);
        GROUPS.put("sl-skin-xmas", HOLIDAY);
        GROUPS.put("sl-skin-doctor", CIVIL);
        GROUPS.put("sl-skin-emg", ARMY);
        GROUPS.put("sl-skin-fs", ARMY);
        GROUPS.put("sl-skin-vgs", ARMY);
        GROUPS.put("sl-skin-bandit", OUTLAWS);
        GROUPS.put("sl-skin-ghillie-desert", ARMY);
        GROUPS.put("sl-skin-tundra", OUTLAWS);
        GROUPS.put("sl-skin-stalker", OUTLAWS);
        GROUPS.put("sl-skin-gangsta", OUTLAWS);
        GROUPS.put("sl-skin-siber", OUTLAWS);
        GROUPS.put("sl-skin-mariachi", CIVIL);
        GROUPS.put("sl-skin-recon", ARMY);
        GROUPS.put("sl-skin-bones", OUTLAWS);
        GROUPS.put("sl-skin-cerberus", ARMY);
        GROUPS.put("sl-skin-vdv", ARMY);
        GROUPS.put("sl-skin-soviet", ARMY);
        GROUPS.put("sl-skin-german", ARMY);
        GROUPS.put("sl-skin-sas", ARMY);
        GROUPS.put("sl-skin-gardsman", ARMY);
        GROUPS.put("sl-skin-cs3b", OUTLAWS);
        GROUPS.put("sl-skin-ranger", ARMY);
        GROUPS.put("sl-skin-combine", REFS);
        GROUPS.put("sl-skin-survivor", OUTLAWS);
        GROUPS.put("sl-skin-mafia", OUTLAWS);
        GROUPS.put("sl-skin-captain", ARMY);
        GROUPS.put("sl-skin-dusty", ARMY);
        GROUPS.put("sl-skin-sniper", ARMY);
        GROUPS.put("sl-skin-hell", ARMY);
        GROUPS.put("sl-skin-phantom", ARMY);
        GROUPS.put("sl-skin-gsg9", ARMY);
        GROUPS.put("sl-skin-navi", ARMY);
        GROUPS.put("sl-skin-marksman", ARMY);
        GROUPS.put("sl-skin-bill", REFS);
        GROUPS.put("sl-skin-officer", ARMY);
        GROUPS.put("sl-skin-krieg", ARMY);
        GROUPS.put("sl-skin-vietcong", ARMY);
        GROUPS.put("sl-skin-jonny", REFS);
        GROUPS.put("sl-skin-nva", ARMY);
        GROUPS.put("sl-skin-sobr", ARMY);
        GROUPS.put("sl-skin-diversionist", OUTLAWS);
        GROUPS.put("sl-skin-marines", ARMY);
        GROUPS.put("sl-skin-bope", ARMY);
        GROUPS.put("sl-skin-militia", OUTLAWS);
        GROUPS.put("sl-skin-frost", HOLIDAY);
        GROUPS.put("sl-skin-arctic", OUTLAWS);
        GROUPS.put("sl-skin-elf", HOLIDAY);
        GROUPS.put("sl-skin-kobra", ARMY);
        GROUPS.put("sl-skin-usmc", ARMY);
        GROUPS.put("sl-skin-2cher", OTHER);
        GROUPS.put("sl-skin-operator", ARMY);
        GROUPS.put("sl-skin-sergeant", ARMY);
        GROUPS.put("sl-skin-t800", REFS);
        GROUPS.put("sl-skin-agent", ARMY);
        GROUPS.put("sl-skin-medic", CIVIL);
        GROUPS.put("sl-skin-loyalist", OUTLAWS);
        GROUPS.put("sl-skin-bunde", ARMY);
        GROUPS.put("sl-skin-diane", CIVIL);
        GROUPS.put("sl-skin-para", ARMY);
        GROUPS.put("sl-skin-bear", ARMY);
        GROUPS.put("sl-skin-gentleman", CIVIL);
        GROUPS.put("sl-skin-fsg", ARMY);
        GROUPS.put("sl-skin-new", HOLIDAY);
        GROUPS.put("sl-skin-delta", ARMY);
        GROUPS.put("sl-skin-jtf2", ARMY);
        GROUPS.put("sl-skin-st6", ARMY);
        GROUPS.put("sl-skin-coor", ARMY);
        GROUPS.put("sl-skin-invader", OUTLAWS);
        GROUPS.put("sl-skin-clown", REFS);
        GROUPS.put("sl-skin-ronald", REFS);
        GROUPS.put("sl-skin-insurgent", OUTLAWS);
        GROUPS.put("sl-skin-foster", CIVIL);
        GROUPS.put("sl-skin-reaper", OUTLAWS);
        GROUPS.put("sl-skin-sof", ARMY);
        GROUPS.put("sl-skin-warrior", OUTLAWS);
        GROUPS.put("sl-skin-trapper", OUTLAWS);
        GROUPS.put("sl-skin-b800", REFS);
        GROUPS.put("sl-skin-fbr", ARMY);
        GROUPS.put("sl-skin-spectator", OTHER);
        GROUPS.put("sl-skin-hunt", OUTLAWS);
        GROUPS.put("sl-skin-urban", OUTLAWS);
        GROUPS.put("sl-skin-terror", OUTLAWS);
        GROUPS.put("sl-skin-spec", ARMY);
        GROUPS.put("sl-skin-peace", ARMY);
        GROUPS.put("sl-skin-comm", ARMY);
        GROUPS.put("sl-skin-unk", OUTLAWS);
        GROUPS.put("sl-skin-nut", HOLIDAY);
        GROUPS.put("sl-skin-master", CIVIL);
        GROUPS.put("sl-skin-fsa", ARMY);
        GROUPS.put("sl-skin-raider", OUTLAWS);
        GROUPS.put("sl-skin-swat", ARMY);
        GROUPS.put("sl-skin-pmc", ARMY);
        GROUPS.put("sl-skin-order", OTHER);
        GROUPS.put("sl-skin-sledge", OTHER);
        GROUPS.put("sl-skin-larry", CIVIL);
        GROUPS.put("sl-skin-emil", OTHER);
        GROUPS.put("sl-skin-aut", ARMY);
        GROUPS.put("sl-skin-erik", CIVIL);
        GROUPS.put("sl-skin-nikolay", CIVIL);
        GROUPS.put("sl-skin-dancer", CIVIL);
        GROUPS.put("sl-skin-deadman", OUTLAWS);
        GROUPS.put("sl-skin-maniac", OUTLAWS);
        GROUPS.put("sl-skin-rudolf", CIVIL);
        GROUPS.put("sl-skin-shinobi", REFS);
        GROUPS.put("sl-skin-pathfinder", ARMY);
        GROUPS.put("sl-skin-fantomas", REFS);
        GROUPS.put("sl-skin-jack", REFS);
        GROUPS.put("sl-skin-fir", HOLIDAY);
        GROUPS.put("sl-skin-silverhand", REFS);
        GROUPS.put("sl-skin-faceless", OUTLAWS);
        GROUPS.put("sl-skin-liberator", OUTLAWS);
        GROUPS.put("sl-skin-demoman", REFS);
        GROUPS.put("sl-skin-cn", OUTLAWS);
        GROUPS.put("sl-skin-juggernaut", ARMY);
        GROUPS.put("sl-skin-paratrooper", ARMY);
        GROUPS.put("sl-skin-ratnik", ARMY);
        GROUPS.put("sl-skin-revo", OUTLAWS);
        GROUPS.put("sl-skin-polar", OUTLAWS);
        GROUPS.put("sl-skin-gurza", ARMY);
        GROUPS.put("sl-skin-preacher", CIVIL);
        GROUPS.put("sl-skin-condor", ARMY);
        GROUPS.put("sl-skin-depth", OUTLAWS);
        GROUPS.put("sl-skin-groom", CIVIL);
        GROUPS.put("sl-skin-exo", OUTLAWS);
        GROUPS.put("sl-skin-kekov", CIVIL);
        GROUPS.put("sl-skin-jester", REFS);
        GROUPS.put("sl-skin-mask", REFS);
        GROUPS.put("sl-skin-sailor", CIVIL);
        GROUPS.put("sl-skin-berill", OUTLAWS);
        GROUPS.put("sl-skin-velvet", CIVIL);
        GROUPS.put("sl-skin-robber", OUTLAWS);
        GROUPS.put("sl-skin-crawler", OUTLAWS);
        GROUPS.put("sl-skin-shadow", OUTLAWS);
        GROUPS.put("sl-skin-bedouin", OUTLAWS);
        GROUPS.put("sl-skin-grin", REFS);
        GROUPS.put("sl-skin-alpine", OUTLAWS);
        GROUPS.put("sl-skin-sniper-wolf", ARMY);
        GROUPS.put("sl-skin-snowdrift", HOLIDAY);
        GROUPS.put("sl-skin-rfe", ARMY);
        GROUPS.put("sl-skin-protect", OUTLAWS);
        GROUPS.put("sl-skin-protect2", OUTLAWS);
        GROUPS.put("sl-skin-protect3", OUTLAWS);
    }

    public static String of(String id)
    {
        String group = GROUPS.get(id);
        return group != null ? group : OTHER;
    }

    public static int order(String group)
    {
        for (int i = 0; i < ORDER.length; i++)
        {
            if (ORDER[i].equals(group))
                return i;
        }

        return ORDER.length;
    }
}

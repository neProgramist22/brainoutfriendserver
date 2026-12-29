import com.desertkun.brainout.client.PlayerClient;
import static com.desertkun.brainout.utils.FriendSkills.*;

// Call on the game thread with a disposable, logged-in QA account only.
public final class ProgressionRegression {
    public static void verify(PlayerClient pc) {
        if (!"audiotest".equals(pc.getAccount())) throw new IllegalStateException("QA account required");
        var p = pc.getProfile();
        for(int q=0;q<15;q++)p.setInt(key(q),0);
        for(int q=0;q<TARGET.length;q++)p.setInt(goal(q),0);
        p.setInt("friends-rescue-count",0);
        p.setInt("skillpts",0);
        int total=0;
        for(int q=0;q<TARGET.length;q++){
          pc.skills.add(q,TARGET[q]-1);
          if(p.getInt("skillpts",-1)!=total)throw new AssertionError("early "+q);
          pc.skills.add(q,1);
          if(q==23){
            if(p.getInt("skillpts",-1)!=total)throw new AssertionError("distinct");
            for(int d=0;d<3;d++)pc.skills.rescued("test-distinct-"+System.nanoTime());
          }
          total+=POINTS[q];
          if(p.getInt("skillpts",-1)!=total)throw new AssertionError("points "+q);
          pc.skills.add(q,1000);
          if(p.getInt("skillpts",-1)!=total)throw new AssertionError("duplicate "+q);
        }
        System.out.println("POINTS "+TARGET.length+"/"+TARGET.length+" total="+total);
        int n=0,min=999,max=0;
        for(int i=0;i<5;i++)for(int j=i+1;j<5;j++)
        for(int u=5;u<9;u++)for(int v=u+1;v<9;v++)
        for(int x=9;x<13;x++)for(int y=x+1;y<13;y++)for(int topSkill=13;topSkill<15;topSkill++){
         for(int q=0;q<15;q++)p.setInt(key(q),0);
         for(int q:new int[]{i,j,u,v,x,y,topSkill}){
          if(!open(p,q))throw new AssertionError("locked "+q);
          p.setInt(key(q),COST[q].length);
         }
         if(!open(p,27-topSkill)||!validBuild(p))throw new AssertionError("tier 4");
         min=Math.min(min,spent(p));max=Math.max(max,spent(p));n++;
         p.setInt(key(27-topSkill),1);
         if(validBuild(p)!=(spent(p)<=total))throw new AssertionError("both skills budget");
        }
        System.out.println("COMBINATIONS "+n+" "+min+" "+max);
        if (total != 52 || n != 720 || min != 43 || max != 50)
            throw new AssertionError("Unexpected progression budget");
    }
}

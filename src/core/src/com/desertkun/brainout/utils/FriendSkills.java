package com.desertkun.brainout.utils;

import com.desertkun.brainout.BrainOut;
import com.desertkun.brainout.data.active.*;
import com.desertkun.brainout.online.UserProfile;

public final class FriendSkills {
    private FriendSkills() {}
    public static final String[] KEYS = "hardening immunity first-aid metabolism loader toughness trader dexterity heavyweight vitality stabilization athlete composure second-wind sapper".split(" ");
    public static final String[] NAMES = {"Закалка", "Иммунитет", "Первая помощь", "Метаболизм", "Грузчик", "Стойкость", "Торгаш", "Ловкость рук", "Тяжеловес", "Живучесть", "Стабилизация", "Атлет", "Собранность", "Второе дыхание", "Сапёр"};
    public static final String[] DESC = {"Предел здоровья при замерзании", "Снижение получаемой радиации", "Бонус ко всему входящему лечению", "Длительность положительных эффектов", "Дополнительная грузоподъёмность", "Высота падения до перелома", "Бонус к цене продажи", "Скорость снаряжения магазина патронами", "Снижение штрафа за перегруз", "Дополнительное максимальное здоровье", "Снижение отдачи при беге с зажатым Shift", "Скорость бега. Не влияет на движение сидя и лёжа", "Здоровье после подъёма самостоятельно или с чужой помощью", "Позволяет подняться дважды за одну жизнь. Здоровье при каждом подъёме зависит от Собранности.", "У края зоны срабатывания нажми клавишу обезвреживания и не двигайся 20 секунд. Клеймора попадёт в рюкзак. Её можно установить или продать. Клавиша меняется в управлении."};
    public static final String[] VALUES = {"75 / 100 / 150 HP", "10 / 15 / 25 %", "10 / 20 / 30 %", "10 / 15 / 25 %", "1 / 3 / 5 кг", "10 / 15 / 20 %", "5 / 10 / 15 %", "20 / 35 / 50 %", "10 / 20 / 35 %", "15 / 25 / 50 HP", "10 / 15 / 25 %", "2 / 6 / 10 %", "75 / 100 / 150 HP", "2 подъёма", "20 с"};
    public static final int[][] COST = {{1, 2, 3}, {1, 1, 2}, {1, 2, 2}, {1, 1, 2}, {1, 2, 2}, {2, 2, 2}, {2, 2, 2}, {1, 3, 5}, {1, 2, 3}, {2, 3, 4}, {2, 2, 4}, {1, 3, 5}, {1, 3, 5}, {6}, {6}};
    public static final String[] GOALS = {"Разведчик", "Хирург", "Жертва", "Мясник", "Стрелок", "Чекист", "Пулемётчик", "Энтузиаст", "Взломщик", "Коллекционер", "Своих не бросаем", "На своих двоих", "Ночная смена", "Орнитолог", "Кладовщик", "Инкассатор", "Первая ставка", "Везунчик", "Распаковка", "Находка", "Банковское дело", "Глубокий рейд", "До рассвета", "Санитар", "Дальнобойщик"};
    public static final String[] CONDITIONS = {"Выйти из зоны 5 раз", "Использовать аптечку 10 раз", "Погибнуть 100 раз", "Победить игроков ножом 5 раз", "Совершить 25 убийств игроков из основного оружия", "Победить 3 игроков гранатой", "Израсходовать 2 000 патронов", "Провести в зоне 5 часов", "Вскрыть 3 сейфа", "Вынести 5 жетонов игроков", "Поднять другого игрока 3 раза", "Самостоятельно встать и выйти из зоны", "Уничтожить 10 зомби", "Сбить 3 атакующих ворон", "Вынести жёлтый ящик с вышки", "Подобрать 3 000 бумажных рублей суммарно", "Сделать 10 круток, включая серии", "Получить первый джекпот", "Открыть 5 обычных кейсов", "Разблокировать 5 разных скинов из кейсов", "Открыть хранилище и вынести золотой Дигл за одну вылазку", "Запустить лифт в бункере и вернуться живым", "Убить 5 зомби за одну ночь и успешно выйти из зоны", "Поднять 10 игроков, включая хотя бы 3 разных аккаунта", "Вынести и продать 5 ящиков с вышки"};
    public static final int[] TARGET = {5,10,100,5,25,3,2000,300,3,5,3,1,10,3,1,3000,10,1,5,5,1,1,1,10,5};
    public static final int[] POINTS = {1,1,2,2,2,2,1,2,2,2,2,2,2,2,2,2,1,2,1,2,3,3,3,3,3};
    public static final int[] START = {0,5,9,13,15};
    private static final String[] STATS = new String[KEYS.length];
    static { for(int i=0;i<KEYS.length;i++)STATS[i]="friends-skill-"+KEYS[i]; }
    public static String key(int i) { return STATS[i]; }
    public static String goal(int i) { return "friends-goal-"+i; }
    public static int level(UserProfile p,int i) {
        return p==null?0:Math.min(COST[i].length,Math.max(0,p.getInt(key(i),0)));
    }
    public static int tier(int i) { return i<5?0:i<9?1:i<13?2:3; }
    public static int complete(UserProfile p,int tier) {
        int n=0;
        for(int i=START[tier];i<START[tier+1];i++) if(level(p,i)==COST[i].length)n++;
        return n;
    }
    public static boolean open(UserProfile p,int i) {
        if(i<0||i>=KEYS.length||i>=13&&level(p,27-i)>0)return false;
        for(int t=0;t<tier(i);t++)if(complete(p,t)<2)return false;
        return true;
    }
    public static int spent(UserProfile p) {
        int n=0;
        for(int i=0;i<KEYS.length;i++)for(int j=0;j<level(p,i);j++)n+=COST[i][j];
        return n;
    }
    public static int earned(UserProfile p) {
        int n=0;
        for(int i=0;i<TARGET.length;i++)if(p.getInt(goal(i),0)>=TARGET[i]&&(i!=23||p.getInt("friends-rescue-count",0)>=3))n+=POINTS[i];
        return n;
    }
    public static int available(UserProfile p) {
        return Math.max(0,earned(p)-spent(p));
    }
    public static boolean validBuild(UserProfile p) {
        if(spent(p)>earned(p))return false;
        for(int i=0;i<KEYS.length;i++){
            int n=p.getInt(key(i),0);
            if(n!=level(p,i)||(n>0&&!open(p,i)))return false;
        }
        return true;
    }
    public static float bonus(Object player,int i,float a,float b,float c) {
        if(!(player instanceof PlayerData))return 0;
        switch(level(((PlayerData)player).friendProfile,i)){
            case 1:return a;
            case 2:return b;
            case 3:return c;
            default:return 0;
        }
    }
    public static ActiveData stash(PlayerData p) {
        if(p==null||BrainOut.OnlineEnabled()||!"intro-4".equals(p.getDimension())||p.getMap()==null||!p.getMap().isSafeMap())return null;
        ActiveData best=null;
        for(ActiveData a:p.getMap().getActives().values()){
            if(a.getCreator()!=null&&"personal-container".equals(a.getCreator().getID())&&
                (best==null||a.getX()>best.getX()))best=a;
        }
        return best;
    }
    public static boolean near(PlayerData p) {
        ActiveData a=stash(p);
        return a!=null&&p.isAlive()&&!p.isWounded()&&Math.abs(p.getX()-a.getX()+5f)<2.4f&&Math.abs(p.getY()-a.getY())<3f;
    }
}

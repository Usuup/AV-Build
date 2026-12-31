package com.usuup.arcanevault;
import java.util.*;
public final class OathboundQuestClientState {
 private static final Map<UUID,Progress> PROGRESS=new HashMap<>();
 private OathboundQuestClientState(){}
 public static void update(OathboundQuestSyncPayload p){PROGRESS.put(p.weaponId(),new Progress(p.defenderOfTheRealm(),p.slayersDuty(),p.shieldOfTheRealm(),p.guardianOfTheVillage(),p.aCureForThePlague(),p.questListHidden()));}
 public static Progress get(UUID id){return PROGRESS.get(id);}
 public static void clear(){PROGRESS.clear();}
 public record Progress(int defenderOfTheRealm,int slayersDuty,int shieldOfTheRealm,int guardianOfTheVillage,int aCureForThePlague,boolean questListHidden){
  public boolean isComplete(){return defenderOfTheRealm>=5&&slayersDuty>=500&&shieldOfTheRealm>=100&&guardianOfTheVillage>=100&&aCureForThePlague>=50;}
 }
}

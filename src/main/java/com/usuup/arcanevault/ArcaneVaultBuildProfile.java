package com.usuup.arcanevault;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
public final class ArcaneVaultBuildProfile {
    private static final String PROFILE;
    private static final float TAILWIND_TRADER_OFFER_CHANCE,MAGNETISM_CRIMSON_POLE_DROP_CHANCE,MAGNETISM_AZURE_POLE_DROP_CHANCE;
    static {
        Properties p=new Properties();
        try(InputStream in=ArcaneVaultBuildProfile.class.getResourceAsStream("/arcanevault-build.properties")){
            if(in==null)throw new IllegalStateException("Missing arcanevault-build.properties in the mod JAR.");
            p.load(in);
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
        PROFILE=p.getProperty("profile","").trim();
        if(!PROFILE.equals("release")&&!PROFILE.equals("test-100"))throw new IllegalStateException("Unsupported ArcaneVault build profile: "+PROFILE);
        float traderExpected=PROFILE.equals("test-100")?1.0F:0.50F,magExpected=PROFILE.equals("test-100")?1.0F:0.30F;
        TAILWIND_TRADER_OFFER_CHANCE=read(p,"tailwind_trader_offer_chance",traderExpected);
        MAGNETISM_CRIMSON_POLE_DROP_CHANCE=read(p,"magnetism_crimson_pole_drop_chance",magExpected);
        MAGNETISM_AZURE_POLE_DROP_CHANCE=read(p,"magnetism_azure_pole_drop_chance",magExpected);
    }
    private ArcaneVaultBuildProfile(){}
    private static float read(Properties p,String key,float expected){
        final float v;try{v=Float.parseFloat(p.getProperty(key,"NaN").trim());}catch(NumberFormatException e){throw new ExceptionInInitializerError(e);}
        if(!Float.isFinite(v)||Math.abs(v-expected)>1.0E-6F)throw new IllegalStateException(key+" does not match build profile "+PROFILE);
        return v;
    }
    public static String name(){return PROFILE;}
    public static boolean isTestProfile(){return PROFILE.equals("test-100");}
    public static float tailwindTraderOfferChance(){return TAILWIND_TRADER_OFFER_CHANCE;}
    public static float magnetismCrimsonPoleDropChance(){return MAGNETISM_CRIMSON_POLE_DROP_CHANCE;}
    public static float magnetismAzurePoleDropChance(){return MAGNETISM_AZURE_POLE_DROP_CHANCE;}
}

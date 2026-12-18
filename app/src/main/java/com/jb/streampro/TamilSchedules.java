package com.jb.streampro;
import java.util.*;

/**
 * Offline hints for mixed TV folders only. Public programme titles use compact
 * comparison keys and broadcast year windows. A year on its own never matches.
 * No provider IDs, viewer data or requests to a third-party service.
 * Reference tables (2019–26 premiere years, coverage through 2026):
 * https://en.wikipedia.org/wiki/List_of_programmes_broadcast_by_Star_Vijay
 * https://en.wikipedia.org/wiki/List_of_programmes_broadcast_by_Sun_TV_(India)
 * https://en.wikipedia.org/wiki/List_of_programmes_broadcast_by_Zee_Tamil
 * https://en.wikipedia.org/wiki/List_of_programmes_broadcast_by_Colors_Tamil
 */
final class TamilSchedules {
    private static final Map<String,String> channels=new HashMap<>();
    private static void add(String network,int first,int last,String names){
        for(String name:names.split(" "))for(int y=first;y<=last;y++){
            String key=y+"/"+name;
            String old=channels.get(key);
            channels.put(key,old==null||old.equals(network)?network:"");
        }
    }
    static {
        add("colors",2019,2019,"malar thari");
        add("colors",2020,2021,"uyire");
        add("colors",2020,2022,"amman idhayathaithirudathe");
        add("colors",2021,2022,"abhitailor engaveetumeenakshi jagamethanthiramkadhaigal sillunuorukaadhal");
        add("colors",2022,2022,"idhusollamarandhakadhai kandanaalmudhal manthirapunnagai meera nammamaduraisisters pachakili vallithirumanam");
        add("colors",2022,2023,"jamelaa");
        add("sun",2019,2019,"pournami");
        add("sun",2019,2020,"chocolate rasaathi tamilselvi");
        add("sun",2019,2021,"agninatchathiram nila");
        add("sun",2019,2022,"alavudeen");
        add("sun",2019,2023,"magarasi pandavarillam");
        add("sun",2020,2021,"deviadiparashakti");
        add("sun",2020,2022,"chithi2 pooveunakkaga");
        add("sun",2020,2023,"abhiyumnaanum kannanakanne thirumagal");
        add("sun",2020,2024,"anbevaa vanathaipola");
        add("sun",2021,2021,"jothi");
        add("sun",2021,2023,"thalattu");
        add("sun",2021,2024,"sundari");
        add("sun",2021,2026,"kayal");
        add("sun",2022,2024,"ethirneechal iniya priyamaanathozhi");
        add("sun",2022,2025,"sevvanthi");
        add("sun",2022,2026,"anandharagam ilakkiya");
        add("sun",2023,2023,"nethra");
        add("sun",2023,2024,"meena mrmanaivi poovathalaya");
        add("sun",2023,2025,"malar");
        add("sun",2023,2026,"pudhuvasantham singapennae");
        add("sun",2024,2025,"anamika punnagaipoove ramayanam ranjani");
        add("sun",2024,2026,"annam ethirneechalthodargiradhu lakshmi malli manamagalevaa marumagal moondrumudichu punitha");
        add("sun",2025,2026,"aadukalam chellamechellame hanuman poongodi vinodhini");
        add("sun",2026,2026,"abirami bhairavi irumalargal kurinji siragugal tulasi");
        add("vijay",2019,2019,"anjali thazhampoo");
        add("vijay",2019,2020,"ayuthaezhuthu sivamanasulasakthi");
        add("vijay",2019,2021,"kaatrinmozhi sundarineeyumsundarannaanum thaenmozhiba");
        add("vijay",2019,2023,"bharathikannamma");
        add("vijay",2020,2020,"bommukuttyammavukku");
        add("vijay",2020,2021,"anbudankushi");
        add("vijay",2020,2022,"senthoorapoove velaikaran");
        add("vijay",2020,2023,"rajarani2");
        add("vijay",2020,2025,"baakiyalakshmi");
        add("vijay",2021,2021,"rajapaarvai velammal");
        add("vijay",2021,2022,"paavamganesan vaidhegikaathirundhaal");
        add("vijay",2021,2023,"kaatrukkennaveli mounaraagam2 nammaveetuponnu thendralvandhuennaithodum");
        add("vijay",2021,2024,"muthazhagu thamizhumsaraswathiyum");
        add("vijay",2022,2022,"bharatidasancolony");
        add("vijay",2022,2023,"eeramanarojave2 kannekalaimaane");
        add("vijay",2022,2024,"chellamma");
        add("vijay",2023,2023,"bharathikannamma2");
        add("vijay",2023,2024,"kizhakkuvaasal modhalumkaadhalum");
        add("vijay",2023,2025,"aahakalyanam neenaankaadhal ponni");
        add("vijay",2023,2026,"mahanadhi pandianstores2 sakthiveltheeyaaiorutheeraakaadhal siragadikkaaasai");
        add("vijay",2024,2025,"panivizhummalarvanam thangamagal veetukuveeduvaasapadi");
        add("vijay",2024,2026,"chinnamarumagal kanmanianbudan");
        add("vijay",2025,2026,"ayyanarthunai dhanam magaleenmarumagale poongatruthirumbuma sindhubairavikacheriarambam thendrallemellapesu");
        add("vijay",2026,2026,"azhagaeazhagu kadhalkadhalkadhal kanaakandenadi onnairukkakaththukanum suttumvizhisudare thaimaaman");
        add("zee",2019,2020,"kandukondainkandukondain nachiyarpuram");
        add("zee",2019,2021,"rajamagal sathya");
        add("zee",2019,2022,"gokulathilseethai");
        add("zee",2019,2023,"rettairoja");
        add("zee",2020,2021,"neethaneenthanponvasantham suryavamsam");
        add("zee",2020,2022,"endrendrumpunnagai thirumathihitler");
        add("zee",2021,2022,"anbesivam chithirampesuthadi oruoorlarendurajakumari pudhupudhuarthangal sathya2");
        add("zee",2021,2023,"deivamthanthapoove peranbu rajini");
        add("zee",2021,2025,"ninaithaleinikkum");
        add("zee",2022,2024,"amudhavumannalakshmiyum indira meenakshiponnunga");
        add("zee",2022,2025,"maari");
        add("zee",2022,2026,"karthigaideepam");
        add("zee",2023,2024,"naladamayanthi sandakozhi seetharaman");
        add("zee",2023,2026,"anna idhayam sandhyaraagam");
        add("zee",2024,2025,"mounampesiyadhe nenjathaikilladhe ninaithenvandhai valliyinvelan");
        add("zee",2024,2026,"veera");
        add("zee",2025,2025,"manasellam");
        add("zee",2025,2026,"annamalaikudumbam avalvaruvala ayali chinnanchirukiliye gettimelam parijatham salangaioli thirumangalyam varisu");
        add("zee",2026,2026,"samanthi vaagaisoodavaa");
    }
    static String lookup(String title,String year){
        if(year==null||!year.matches("20[0-9]{2}"))return "";
        String name=CuratedRoute.words(title).trim().replaceFirst(" (tamil|tam|தமிழ்)$","")
            .replaceFirst(" (season |s)?0([1-9])$"," $2").replace(" ","");
        if(name.length()<4)return "";
        switch(name){
            case "singappenne":name="singapennae";break;
            case "ethirneechalthodargirathu":name="ethirneechalthodargiradhu";break;
            case "thulasi":name="tulasi";break;
            case "thendralemellapesu":name="thendrallemellapesu";break;
            case "thaaimaaman":name="thaimaaman";break;
            case "paarijatham":name="parijatham";break;
            case "chinnansirukiliye":name="chinnanchirukiliye";break;
            case "nenjathaikillathe":name="nenjathaikilladhe";break;
            case "barathikannamma":name="bharathikannamma";break;
            case "idhayathaithirudathey":name="idhayathaithirudathe";break;
            case "idhusollamaranthakadhai":name="idhusollamarandhakadhai";break;
            case "manthirapunnaghai":name="manthirapunnagai";break;
            case "eeramaanarojaavey2":name="eeramanarojave2";break;
        }
        return channels.getOrDefault(year+"/"+name,"");
    }
}

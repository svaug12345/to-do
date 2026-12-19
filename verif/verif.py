import subprocess as sp, time, re, os, traceback
import xml.etree.ElementTree as ET
os.makedirs("shots",exist_ok=True); log=open("shots/log.txt","w")
def say(*a): print(*a,flush=True); print(*a,file=log,flush=True)
def adb(*a): return sp.run(["adb",*a],capture_output=True,text=True).stdout
def sh(c): return adb("shell",c)
def shot(n): time.sleep(1); open(f"shots/{n}.png","wb").write(sp.run(["adb","exec-out","screencap","-p"],capture_output=True).stdout)
def nodes():
    for _ in range(5):
        sh("uiautomator dump /sdcard/u.xml"); x=adb("exec-out","cat","/sdcard/u.xml")
        try: return [n.attrib for n in ET.fromstring(x).iter("node")]
        except Exception: time.sleep(1)
    return []
def find(s,exact=True):
    for n in nodes():
        for k in("text","content-desc"):
            if (n[k]==s if exact else s in n[k]): return n
def c(n): a=list(map(int,re.findall(r"\d+",n["bounds"]))); return (a[0]+a[2])//2,(a[1]+a[3])//2
def tap(s,exact=True):
    n=find(s,exact)
    if not n: say("INTROUVABLE",s,[x["text"] or x["content-desc"] for x in nodes() if x["text"] or x["content-desc"]]); shot("echec"); raise SystemExit(1)
    x,y=c(n); sh(f"input tap {x} {y}"); time.sleep(.8)
def check(name,ok): say("OK  " if ok else "ECHEC",name)
def field():
    n=[n for n in nodes() if "EditText" in n["class"]][-1]; x,y=c(n); sh(f"input tap {x} {y}"); time.sleep(1)
def typ(t): sh("input text '"+t.replace(" ","%s")+"'"); time.sleep(.5)
def start(): sh("am start -W -n com.svaug.todo/.MainActivity"); time.sleep(3)
APK="app/build/outputs/apk/release/app-release.apk"
def main():
    say(adb("install","-r",APK)); start(); shot("01-vide")
    field()
    for t in ("Acheter du pain","Appeler le garage","Arroser les plantes"): typ(t); (sh("input tap 992 2180") if t.startswith("Arroser") else tap("Ajouter")); time.sleep(1)
    shot("02-clavier"); check("3 perso",bool(find("Perso (3)")))
    sh("input keyevent 4"); time.sleep(1)
    tap("Supprimer : Appeler le garage"); check("supprimee",not find("Appeler le garage")); shot("03-supprimee")
    tap("Supprimer : Acheter du pain"); tap("Annuler"); time.sleep(1); check("annuler",bool(find("Acheter du pain")))
    x,y=c(find("Arroser les plantes")); sh(f"input swipe {x+300} {y} {x-500} {y} 250"); time.sleep(1.2)
    check("glisser supprime",not find("Arroser les plantes")); tap("Annuler"); time.sleep(1)
    check("annuler glisser",bool(find("Arroser les plantes")) and bool(find("Perso (2)"))); shot("04-annule")
    tap("Terminée : Acheter du pain"); check("cochee",bool(find("1 terminée")) and bool(find("Perso (1)"))); shot("05-cochee")
    sh("""am start -W -a android.intent.action.SEND -t text/plain -n com.svaug.todo/.MainActivity --es android.intent.extra.TEXT '- Relancer le fournisseur
- Preparer le comite
- Valider le budget 2027 avec le controle de gestion avant la reunion de jeudi'"""); time.sleep(2); shot("06-partage")
    say("partage:",bool(find("Ajouter ces 3 tâches")) )
    ns=[n for n in nodes() if n["text"]=="Pro"]; x,y=c(ns[-1]); sh(f"input tap {x} {y}"); time.sleep(1.5)
    check("partage vers Pro",bool(find("Pro (3)"))); shot("07-pro")
    tap("Relancer le fournisseur"); shot("08-modifier"); tap("Tâche pro"); tap("Enregistrer"); check("changee de liste",bool(find("Pro (2)")) and bool(find("Perso (2)")))
    tap("À propos et mises à jour"); tap("Chercher une mise à jour"); time.sleep(4); shot("09-apropos"); sh("input keyevent 4"); time.sleep(1)
    sh("am force-stop com.svaug.todo"); start(); check("taches gardees apres redemarrage",bool(find("Pro (2)")) and bool(find("Perso (2)")))
    tap("Perso (2)"); tap("Tout effacer"); check("tout effacer",not find("Acheter du pain")); shot("10-fin")
    sh("settings put system font_scale 1.5"); start(); shot("11-gros-texte")
    crash=adb("logcat","-d","-b","crash"); check("aucun plantage","com.svaug.todo" not in crash); say(crash[-1500:])
try: main()
except BaseException: say(traceback.format_exc()); shot("erreur")

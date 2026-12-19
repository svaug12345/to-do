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
import urllib.request as U, json
def dump(): return json.loads(U.urlopen("http://localhost:8787/dump").read())
def menu(x): tap("Menu"); tap(x)
def has(*a): return all(find(x) for x in a)
def main():
    say(adb("install","-r",APK)); start(); shot("01-vide"); check("Pro masque",not find("Pro",False))
    field()
    for t in ("Acheter du pain","Appeler le garage","Arroser les plantes"): typ(t); (sh("input tap 992 2180") if t.startswith("Arroser") else tap("Ajouter")); time.sleep(1)
    check("3 taches",has("Du jour (3)")); sh("input keyevent 4"); time.sleep(1)
    tap("Supprimer : Appeler le garage"); check("supprimee",not find("Appeler le garage")); tap("Annuler"); time.sleep(1); check("annuler",has("Appeler le garage","Du jour (3)"))
    x,y=c(find("Arroser les plantes")); sh(f"input swipe {x+300} {y} {x-500} {y} 250"); time.sleep(1.2)
    check("glisser supprime",not find("Arroser les plantes")); tap("Annuler"); time.sleep(1); check("annuler glisser",has("Arroser les plantes"))
    tap("Terminée : Acheter du pain"); check("cochee",has("1 terminée","Du jour (2)")); shot("02-cochee")
    tap("+ Liste"); typ("Valise ski"); shot("03-nouvelle-liste"); tap("Créer"); field(); typ("Gants"); tap("Ajouter"); typ("Masque"); tap("Ajouter"); sh("input keyevent 4"); time.sleep(1)
    check("liste specifique",has("Valise ski (2)","Gants")); shot("04-liste")
    tap("Menu"); shot("05-menu"); tap("Ouvrir la liste Pro"); check("Pro ouvert",has("Pro","Cette liste est vide.\nAjoute une tâche juste en dessous.")); shot("06-pro"); menu("Fermer la liste Pro"); check("Pro referme",not find("Pro"))
    sh("""am start -W -a android.intent.action.SEND -t text/plain -n com.svaug.todo/.MainActivity --es android.intent.extra.TEXT '- Relancer le fournisseur
- Valider le budget 2027 avec le controle de gestion avant la reunion de jeudi'"""); time.sleep(2); shot("07-partage")
    tap("Pro"); tap("Ajouter"); time.sleep(1)
    # (deux « Ajouter » : celui de la fenetre est le seul visible)
    check("partage vers Pro",has("Pro (2)")); menu("Fermer la liste Pro")
    sh("am start -W -a android.intent.action.SEND -t text/plain -n com.svaug.todo/.MainActivity --es android.intent.extra.TEXT http://10.0.2.2:8787/exec"); time.sleep(8)
    d=dump(); say(d); check("envoye au Sheet",len(d["t"])==8 and [r[1] for r in d["t"]][3]=="Arroser les plantes" and d["l"][1]==["Valise ski"])
    U.urlopen("http://localhost:8787/append",data=json.dumps(["du jour","Ajoute par Claude"]).encode())
    U.urlopen("http://localhost:8787/append",data=json.dumps(["Courses","Lait"]).encode())
    menu("Réglages"); tap("Synchroniser maintenant"); time.sleep(6); shot("08-reglages"); sh("input keyevent 4"); time.sleep(1)
    check("recu de Claude",has("Ajoute par Claude","Courses (1)")); 
    menu("Poser le widget"); time.sleep(3); shot("09-poser"); 
    n=find("Add to home screen",False) or find("Add automatically",False) or find("Add",False)
    if n: x,y=c(n); sh(f"input tap {x} {y}"); time.sleep(3)
    sh("input keyevent 3"); time.sleep(4)
    if not find("Ajouter une tâche"): sh("input swipe 900 1200 100 1200 200"); time.sleep(3)
    shot("10-widget"); check("widget",has("Du jour (3)","Ajoute par Claude"))
    tap("Terminer : Ajoute par Claude"); time.sleep(6); shot("11-widget-coche"); check("coche depuis widget",has("Du jour (2)") and not find("Ajoute par Claude"))
    check("coche dans le Sheet",[r for r in dump()["t"] if r and r[1]=="Ajoute par Claude"][0][2]==True)
    tap("Ajouter une tâche"); time.sleep(3); shot("12-clavier-widget"); check("clavier","mInputShown=true" in sh("dumpsys input_method")); sh("input keyevent 4")
    sh("svc wifi disable; svc data disable"); time.sleep(3); field(); typ("Hors ligne"); tap("Ajouter"); sh("input keyevent 4"); sh("am force-stop com.svaug.todo"); start(); check("gardee hors ligne",has("Hors ligne"))
    sh("svc wifi enable; svc data enable"); time.sleep(25); check("envoyee au retour du reseau","Hors ligne" in str(dump()["t"]))
    menu("Remettre la liste à zéro"); time.sleep(2.5); z=dump(); tap("Annuler"); check("remise a zero",not any(r and r[0]=="Du jour" for r in z["t"])); time.sleep(4); check("annulation de la remise a zero",has("Hors ligne","Du jour (3)"))
    tap("Courses (1)"); menu("Supprimer la liste"); shot("13-suppr-liste"); tap("Supprimer la liste"); time.sleep(5); check("liste supprimee",not find("Courses",False) and "Courses" not in str(dump()))
    tap("Appeler le garage"); shot("14-modifier"); tap("Annuler")
    sh("settings put system font_scale 1.5"); time.sleep(2); start(); shot("15-gros-texte")
    crash=adb("logcat","-d","-b","crash"); check("aucun plantage","com.svaug.todo" not in crash); say(crash[-2500:])
try: main()
except BaseException: say(traceback.format_exc()); shot("erreur")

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
    say(adb("install","-r",APK)); start(); time.sleep(5); shot("01-bandeau"); check("bandeau",has("Version 1.0.0 disponible","Installer"))
    field(); typ("Tache gardee"); tap("Ajouter"); sh("input keyevent 4"); time.sleep(1)
    tap("Installer"); time.sleep(6); shot("02-navigateur"); say(sh("dumpsys activity activities | grep -m2 -i resumed"))
    say(sp.run("curl -sL -o /tmp/ToDo.apk https://github.com/svaug12345/to-do/releases/latest/download/ToDo.apk; ls -l /tmp/ToDo.apk",shell=True,capture_output=True,text=True).stdout)
    say(adb("install","-r","/tmp/ToDo.apk")); start(); time.sleep(5); shot("03-apres")
    check("version",("versionName=1.0.0" in sh("dumpsys package com.svaug.todo | grep versionName"))); check("tache gardee",has("Tache gardee")); check("plus de bandeau",not find("Installer"))
    tap("Menu"); tap("Réglages"); tap("Chercher une mise à jour"); time.sleep(4); check("a jour",has("L'appli est à jour (version 1.0.0).")); shot("04-a-jour")
try: main()
except BaseException: say(traceback.format_exc()); shot("erreur")

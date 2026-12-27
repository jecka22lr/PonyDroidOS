# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 PonyDroidOS
# make.py: writes the accent overlay of every theme here, from its theme.txt, to ../accents/<theme>: the colours of what Android draws itself.
import glob, os
HERE=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..')
THEMES={}
for f in sorted(glob.glob(os.path.join(HERE,'themes','*','theme.txt'))):
    k=dict(l.rstrip('\n').split('=',1) for l in open(f,encoding='utf-8') if '=' in l); THEMES[os.path.basename(os.path.dirname(f))]=(k['name'],k['accent'],k['sel'],k['bar'],k['barText'])
XML='<?xml version="1.0" encoding="utf-8"?>\n'; NS='xmlns:android="http://schemas.android.com/apk/res/android"'
def put(path,text):
    p=os.path.join(HERE,path); os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w',encoding='utf-8',newline='\n').write(text)
def overlay(where,name,pkg,target,cat,label):
    put(where+'/Android.bp','runtime_resource_overlay {\n    name: "%s",\n    certificate: "platform",\n    sdk_version: "current",\n    product_specific: true,\n}\n'%name)
    put(where+'/AndroidManifest.xml',XML+'<manifest %s\n    package="%s">\n    <overlay android:targetPackage="%s" android:category="%s" android:priority="1" />\n    <application android:label="%s" android:hasCode="false" />\n</manifest>\n'%(NS,pkg,target,cat,label))

def accents():
    for t,(label,c,sel,bar,ink) in THEMES.items():
        overlay('accents/'+t,'PonyAccent'+t.capitalize(),'org.ponydroidos.accent.'+t,'android','android.theme.customization.accent_color',label)
        light='%02X%02X%02X'%tuple(int(int(c[i:i+2],16)*.62) for i in(0,2,4))
        put('accents/%s/res/values/colors.xml'%t,XML+'<resources>\n    <color name="accent_device_default_light">#%s</color>\n    <color name="accent_device_default_dark">#%s</color>\n    <color name="ripple_material_light">#%s</color>\n    <color name="ripple_material_dark">#%s</color>\n    <color name="pony_bar">#%s</color>\n    <color name="pony_bar_text">#%s</color>\n    <color name="pony_sel">#%s</color>\n</resources>\n'%(light,c,sel,sel,bar,ink,sel))   # the last two: what the d-pad is on
accents()

# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 PonyDroidOS
# lid.py <out dir>: the sounds of the lid, two soft notes up for open and down for close. Then to mp3; not through loud.sh, they are meant to be quiet.
import math, os, struct, sys, wave
R=44100; N=int(R*.42)
for name,notes in (('open',(783.99,1174.66)),('close',(1174.66,783.99))):
    s=[0.0]*N
    for k,f in enumerate(notes):
        a=int(k*.09*R)
        for i in range(N-a):
            t=i/R; s[a+i]+=min(1,t/.008)*math.exp(-t*14)*(math.sin(2*math.pi*f*t)+.12*math.sin(4*math.pi*f*t))
    m=max(map(abs,s))
    w=wave.open(os.path.join(sys.argv[1],'lid_%s.wav'%name),'wb'); w.setparams((1,2,R,0,'NONE',''))
    w.writeframes(b''.join(struct.pack('<h',int(v/m*8200*min(1,(N-i)/3000))) for i,v in enumerate(s))); w.close()

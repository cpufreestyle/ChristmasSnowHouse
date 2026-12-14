from pathlib import Path
import numpy as np, wave
out=Path(__file__).resolve().parent.parent/'app/src/main/res/raw'
sr=48000
notes={
 "whale":(.74,[(0,587.33,.13),(.13,880,.09),(.23,1174.66,.06)]),
 "train":(.59,[(0,659.25,.13),(.105,783.99,.12),(.202,1046.50,.09)]),
 "bell":(.90,[(0,523.25,.10),(0,659.25,.085),(.16,783.99,.10),(.29,1046.5,.08)]),
 "bridge":(1.38,[(0,523.25,.09),(.12,659.25,.09),(.24,783.99,.10),(.38,1046.50,.10),(.53,1318.51,.09),(.7,1567.98,.06)]),
}
for name,(dur,seq) in notes.items():
    n=int(dur*sr)
    sound=np.zeros(n)
    for at,f,a in seq:
        start=int(at*sr)
        t=np.arange(n-start)/sr
        x=(np.sin(2*np.pi*f*t)*np.exp(-t*5.3)+.21*np.sin(2*np.pi*2.009*f*t)*np.exp(-t*9)+.08*np.sin(2*np.pi*3.98*f*t)*np.exp(-t*16))
        sound[start:]+=a*x*np.minimum(1,t/.009)*np.clip((dur-at-t)/.085,0,1)
    with wave.open(str(out/f'{name}.wav'),'wb') as z:
        z.setnchannels(1);z.setsampwidth(2);z.setframerate(sr);z.writeframes(np.int16(32760*np.clip(sound,-.33,.33)).tobytes())

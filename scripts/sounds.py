"""Synthesize original mono SoundPool effects. Uses only the Python standard library."""
import math,random,wave,struct,pathlib
p=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/res/raw'
random.seed(43)
for name,time,pitch,end,noise,notes in [
 ('fire',.115,430,47,.32,[]),('blast',.53,130,28,.69,[]),
 ('upgrade',.36,1,1,0,[523,784,1046]),('hit',.34,170,38,.4,[]),
 ('win',1.1,1,1,0,[392,523,659,784,1046,1318]),('lose',.79,1,1,0,[392,349,261,196]),
 ('tap',.09,890,640,0,[]),('missile',.29,110,740,.43,[])]:
 with wave.open(str(p/(name+'.wav')),'wb') as w:
  w.setparams((1,2,22050,0,'NONE','NONE'))
  phase=0; data=[]; n=0
  for i in range(int(22050*time)):
   q=i/(time*22050)
   freq=notes[int(q*len(notes))] if notes else end+(pitch-end)*(1-q)**4
   phase+=math.tau*freq/22050
   a=q*len(notes)%1 if notes else q
   env=min(1,a*70)*(1-a)**(1.6 if notes else 2.3)
   n=.61*n+.39*random.uniform(-1,1)
   data.append(int(18000*env*((math.sin(phase)+.24*math.sin(phase*2))*(1-noise)+noise*n*1.6)))
  w.writeframes(struct.pack('<%dh'%len(data),*data))

# Layer a sub-bass pressure wave, sharp initial crack, rumble and reflected tail.
random.seed(27)
rate=22050
samples=[]
rumble=mid=phase=0.
for i in range(int(rate*1.25)):
 t=i/rate
 noise=random.uniform(-1,1)
 rumble=.971*rumble+.029*noise
 mid=.68*mid+.32*noise
 phase+=math.tau*(38+112*math.exp(-21*t))/rate
 snap=.75*noise*math.exp(-45*t)
 boom=math.sin(phase)*.61*math.exp(-6*t)
 tail=(rumble*3.4+mid*.33)*math.exp(-2.9*t)
 echo=.25*samples[i-3571] if i>=3571 else 0.
 samples.append(math.tanh((snap+boom+tail+echo)*1.4))
with wave.open(str(p/'blast.wav'),'wb') as w:
 w.setparams((1,2,rate,0,'NONE','NONE'))
 w.writeframes(struct.pack('<%dh'%len(samples),*[int(x*27500) for x in samples]))

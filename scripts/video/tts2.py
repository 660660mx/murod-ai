from piper import PiperVoice,SynthesisConfig
import wave,subprocess,json,re
src=open('tts.py').read(); S=eval(src[src.index('S={')+2:src.index('async def')])
D=json.load(open('dur.json'))
def dur(f): return float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',f]))
AF='silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,loudnorm=I=-16:TP=-1.5,aresample=48000'
for l,m,f in (('ru','vits-piper-ru_RU-dmitri-medium','ru_RU-dmitri-medium'),('en','vits-piper-en_US-ljspeech-medium','en_US-ljspeech-medium')):
    d=f'm/{m}'; T=PiperVoice.load(f'{d}/{f}.onnx')
    D[l]={}
    for k,t in S[l].items():
        o=f'v/{l}_{k}.wav'
        if k=='say': n={'ru':'ru_RU-denis-medium','en':'en_US-joe-medium'}[l]; i=f'v/{l}_say_r.wav'; w=wave.open(i,'wb'); PiperVoice.load(f'm/vits-piper-{n}/{n}.onnx').synthesize_wav(t,w,syn_config=SynthesisConfig(length_scale=1.1)); w.close()
        else: i=f'v/{l}_{k}_r.wav'; w=wave.open(i,'wb'); T.synthesize_wav(t,w,syn_config=SynthesisConfig(length_scale=.93)); w.close()
        subprocess.run(['ffmpeg','-v','error','-y','-i',i,'-af',AF,'-ac','1',o],check=True); D[l][k]=dur(o)
    print(l,round(sum(D[l].values()),1),{k:round(v,1) for k,v in D[l].items()})
json.dump(D,open('dur.json','w'))

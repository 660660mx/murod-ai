import certifi,os,asyncio,json,subprocess
certifi.where=lambda: os.path.expanduser('~/.ccr/ca-bundle.crt')
import edge_tts
V={'uz':('uz-UZ-MadinaNeural','uz-UZ-SardorNeural'),'ru':('ru-RU-SvetlanaNeural','ru-RU-DmitryNeural'),'en':('en-US-JennyNeural','en-US-GuyNeural')}
S={
'uz':dict(intro='Assalomu alaykum! Bu – bir yuz sakkiz Kard klab, onlayn karta oʻyini.',chat='Telegramda oʻynash uchun Oʻynash tugmasini bosing. Hech narsa oʻrnatish shart emas.',enter='Yoshingizni tasdiqlab, Kirish tugmasini bosing. Tayyor.',inst='Ilova kerak boʻlsa, botdagi faylni yuklab oling va ustiga bosing. Telefon soʻrasa, ruxsat bering, keyin oʻrnating.',play='Oʻynash oson. Rangi yoki qiymati bir xil kartani bosing. Mos karta boʻlmasa, Olaman tugmasini bosing. Bitta kartangiz qolsa, Bitta qoldi tugmasini bosing.',friends='Doʻstlaringizni havola orqali chaqiring yoki kompyuterga qarshi oʻynang.',call='Oʻyin paytida ovozli va video qoʻngʻiroq qilasiz. Kamera faqat oʻzingiz yoqsangiz ishlaydi.',fun='Chat, stikerlar, kulgili reaksiyalar va sovgʻalar ham bor.',v1='Qoʻlingiz bandmi? Karta nomini ayting.',v2='Karta oʻzi tushadi. Buni sozlamalardan yoqasiz.',more='Missiyalar, turnirlar va chempionatlarda bellashing.',outro='Boshlash uchun Oʻynash tugmasini bosing. Omad!',say='yetti chir'),
'ru':dict(intro='Здравствуйте! Это сто восемь Кард клаб, карточная игра онлайн.',chat='Чтобы играть в Телеграме, нажмите кнопку Играть. Устанавливать ничего не нужно.',enter='Подтвердите возраст и нажмите Войти. Готово.',inst='Нужно приложение? Скачайте файл из бота и нажмите на него. Если телефон спросит, разрешите и установите.',play='Играть просто. Нажмите карту той же масти или того же достоинства. Если подходящей нет, возьмите карту. Когда останется одна карта, нажмите кнопку Одна карта.',friends='Позовите друзей по ссылке или играйте против компьютера.',call='Прямо во время игры можно звонить голосом и по видео. Камера работает, только если вы сами её включите.',fun='Есть чат, стикеры, весёлые реакции и подарки.',v1='Руки заняты? Назовите карту вслух.',v2='И карта ляжет сама. Включается это в настройках.',more='Соревнуйтесь в миссиях, турнирах и чемпионатах.',outro='Чтобы начать, нажмите кнопку Играть. Удачи!',say='семь крести'),
'en':dict(intro='Hello! This is one oh eight Card club, an online card game.',chat='To play in Telegram, tap the Play button. There is nothing to install.',enter='Confirm your age and tap Enter. That is all.',inst='Want the app? Download the file from the bot and tap it. If the phone asks, allow it, then install.',play='Playing is easy. Tap a card of the same suit or the same rank. If nothing fits, draw a card. When you have one card left, tap the One left button.',friends='Invite friends with a link, or play against the computer.',call='Make voice and video calls right during the game. The camera works only when you turn it on.',fun='There is chat, stickers, funny reactions and gifts.',v1='Hands busy? Just say the name of the card.',v2='And the card is played. Turn this on in the settings.',more='Compete in missions, tournaments and championships.',outro='To start, tap the Play button. Good luck!',say='seven clubs')}
async def main():
    D={}
    for l,s in S.items():
        D[l]={}
        for k,t in s.items():
            f=f'v/{l}_{k}'
            ok=os.path.exists(f+'.mp3') and os.path.getsize(f+'.mp3')>1500 and os.path.exists(f+'.txt') and open(f+'.txt').read()==t
            for n in range(0 if ok else 40):
                try: await asyncio.wait_for( edge_tts.Communicate(t,V[l][k=='say'],rate='+6%' if k!='say' else '-5%').save(f+'.mp3'),15); open(f+'.txt','w').write(t); break
                except Exception as e: err=e; print('qayta',f,type(e).__name__,flush=True); await asyncio.sleep(20)
            else:
                if not ok: raise err
            subprocess.run(['ffmpeg','-v','error','-y','-i',f+'.mp3','-af','silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse,loudnorm=I=-16:TP=-1.5,aresample=48000','-ac','1',f+'.wav'],check=True)
            D[l][k]=float(subprocess.check_output(['ffprobe','-v','error','-show_entries','format=duration','-of','csv=p=0',f+'.wav']))
        print(l,round(sum(D[l].values()),1),{k:round(x,1) for k,x in D[l].items()})
    json.dump(D,open('dur.json','w'))
asyncio.run(main())

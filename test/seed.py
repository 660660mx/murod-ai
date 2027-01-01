# Sinov bazasini toʻldiradi (faqat mahalliy wrangler bazasi uchun): python3 test/seed.py <sqlite fayl>. Server toʻxtatilgan boʻlsin
import sqlite3,sys,random,time,json,math,datetime as D
random.seed(108); c=sqlite3.connect(sys.argv[1]); NOW=int(time.time()*1000); DAY=86400000; TZ=18000000
day=lambda t:D.datetime.fromtimestamp((t+TZ)/1000,D.timezone.utc).strftime('%Y-%m-%d'); t0=(NOW+TZ)//DAY*DAY-TZ
cols=[d[1] for d in c.execute('pragma table_info(users)')]; base=dict(zip(cols,c.execute('select * from users limit 1').fetchone()))
RG=['TK']*6+['TO']*3+['SA']*4+['FA']*4+['AN']*3+['NG']*2+['QA','QA','SU','BU','BU','XO','QR','NW','JI','SI']
U=[]
for i in range(320):
    cr=t0-int(70*DAY*(1-math.sqrt(random.random())))  # keyinroq koʻproq keladi
    u=dict(base); g=random.choice('mmf'); by=2027-int(min(80,max(18,random.gauss(33,11)))); co,rg=('UZ',random.choice(RG)) if random.random()<.85 else random.choice([('RU','MOW'),('KZ','ALA'),('KR','11'),('TR','34')])
    an=1 if random.random()<.8 else 0
    u.update(id=str(50000000+i),nick=f'Sinov{i}',user=f's{i}',gender=g if an else '',byr=by if an else 0,co=co if an else '',rg=rg if an else '',anqt=cr+1000 if an else 0,created=cr,seen=cr,games=0,wins=0,ms=0,ref=None,lang=random.choice(['uz','uz','uz','ru']),av=str(random.randint(1,40)),s2='')
    U.append(u)
N=70; tot={}
for d in range(N,-1,-1):
    t=t0-d*DAY; k=day(t); wd=D.datetime.fromtimestamp((t+TZ)/1000,D.timezone.utc).weekday(); p=.30*(1.5 if wd>4 else 1)*(.55 if d<8 else 1); ng=0; nu=0
    for u in U:
        if u['created']>t+DAY-1 or random.random()>p: continue
        g=random.randint(1,6); w=random.randint(0,g); ms=g*random.randint(400000,900000); u['games']+=g; u['wins']+=w; u['ms']+=ms; u['seen']=min(NOW-1000,t+random.randint(9*3600000,23*3600000)); ng+=g; nu+=1
        c.execute('insert into days values(?,?,?,?,?,?,0,0)',(u['id'],k,g,w,w*10,ms)); h=(t+random.randint(9,22)*3600000)//3600000; h=min(h,NOW//3600000)
        c.execute('insert or replace into hst values(?,?,?,?,0,?)',(h,u['id'],g,w,ms)); c.execute('insert into plat values(?,?,?,?)',(k,u['id'],random.choice(['apk','apk','web','tg']),'Android 13'))
        if d<20: c.execute('insert into sesd values(?,?,?,?)',(k,u['id'],random.randint(1,4),ms+300000))
        if random.random()<.3: c.execute("insert into led(uid,bit,star,why,by,t) values(?,?,0,?,'',?)",(u['id'],random.choice([500,1000,-700]),random.choice(['kunlik sovgʻa','yutuq','doʻkon']),t+3600000*12+random.randint(0,3600000)))
    tot[k]=(nu,ng)
    for h in range(24):
        H=(t//3600000)+h
        if H>NOW//3600000: break
        a=max(0,int(nu/4*math.sin((h-6)/18*3.14))) if h>6 else 1
        for kk,v in (('on',a),('ws',a*40+5),('game',a//3),('room',a//2),('err',random.randint(0,2)+(3 if d<8 else 0)),('db',500+70-d),('rttn',10),('rtts',10*(90+random.randint(0,60)))): c.execute('insert or replace into ops values(?,?,?)',(H,kk,v))
    c.execute('insert or replace into mmw values(?,?,?,?,?,?)',(k,'4',ng//4,1000,5000,random.randint(1,5)))
c.executemany(f"insert into users({','.join(cols)}) values({','.join('?'*len(cols))})",[[u[x] for x in cols] for u in U])
for i in range(40): c.execute('insert into arch values(?,?,?,?,?,?)',(f'sn{i}',t0-i*DAY//3,'',4,json.dumps([[U[i]['id'],U[i]['nick']],[U[i+1]['id'],U[i+1]['nick']]]),b''))
c.execute("insert into sup(uid,adm,k,x,m,t) values(?,'','t','Kirolmayapman','',?)",(U[0]['id'],NOW-3*DAY)); c.execute("insert into errs values('sg1','server','TypeError: sinov xatosi',140,?,?,0,'')",(NOW-6*DAY,NOW-3600000))
for d in range(1,21): k=day(t0-d*DAY); v=tot[k][1]+(1 if d%2 else -1); c.execute('insert or replace into fcst values(?,?,?,1,?,?,?,?,?,?)',('games',k,k,v,v-5,v+5,'naive-1.0',40,'past'))
c.execute("delete from kv where k in('biD','biT')"); c.commit(); json.dump(tot,open('/tmp/cc/seed.json','w')); print('tayyor',len(U),sum(x[1] for x in tot.values()))

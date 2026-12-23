import json,re,sys
from collections import defaultdict,Counter
import os
W=os.environ.get('CUEGEN_WORK','work')+'/'; R=os.environ.get('CUEGEN_RES','src/main/resources')+'/'
sent=json.load(open(W+'sentences.json')); qh=json.load(open(W+'qh.json')); ID=json.load(open(W+'ids.json'))
qenum=json.load(open(W+'quests_enum.json')); maps=json.load(open(R+'step_mappings.json'))['steps']
_h=json.load(open(sys.argv[1])); hand=_h['cues']; HAND_NOTES=_h.get('notes',[])
def N(s): return re.sub(r'\s+',' ',s.replace('’',"'").replace('‘',"'").replace('–','-').replace('\u00a0',' '))
# ---------- quests
RFD={'RFDDwarf':'MOUNTAIN_DWARF','RFDGoblins':'WARTFACE__BENTNOZE','RFDPiratePete':'PIRATE_PETE','RFDLumbridgeGuide':'LUMBRIDGE_GUIDE','RFDEvilDave':'EVIL_DAVE','RFDAwowogei':'KING_AWOWOGEI','RFDSirAmikVarze':'SIR_AMIK_VARZE','RFDSkrachUglogwee':'SKRACH_UGLOGWEE','RFDFinal':'CULINAROMANCER','RFDStart':'ANOTHER_COOKS_QUEST'}
RFD={k:'RECIPE_FOR_DISASTER__'+v for k,v in RFD.items()}
bycls=defaultdict(list)
for s in qh['steps']:
    if s['cls'] in RFD: s['q']=RFD[s['cls']]
    if s['cls'].startswith('ShieldOfArrav'): s['q']='SHIELD_OF_ARRAV'
    if s['cls']=='ARuffSituation': s['q']='A_RUFF_SITUATION'
    bycls[s['cls']].append(s)
start={k:v['start'] for k,v in qh['quests'].items()}
byq=defaultdict(list)
for s in qh['steps']:
    if s['q']: byq[s['q']].append(s)
# These quests really do start at an object or spot, not by talking to someone.
start['ELEMENTAL_WORKSHOP_I']=dict(kind='Spot',ids=[],pt=[2716,3482,0],dlg=[])
SPOT={'ELEMENTAL_WORKSHOP_I':'search the bookcase','A_NEW_LEAF':'pick a cabbage in the marked field','ETHICALLY_ACQUIRED_ANTIQUITIES':'inspect the empty display case','THE_GARDEN_OF_DEATH':'search the tent','SHADOWS_OF_CUSTODIA':'read the noticeboard','A_PORCINE_OF_INTEREST':'read the notice board','ELEMENTAL_WORKSHOP_II':'search the marked bookcase','SHADES_OF_MORTTON':'search the shelf','DESERT_TREASURE_II__THE_FALLEN_EMPIRE':'try the vault door','BEAR_YOUR_SOUL':'find the Soul journey in the library'}
picked=[]
for q in qenum:
    if q in SPOT: start[q]=dict(start[q],ids=[],kind='Spot'); continue
    st=start.get(q)
    if not(st and st['kind']=='NpcStep' and st.get('pt') and st['ids']):
        c=[s for s in byq[q] if s['kind']=='NpcStep' and s.get('pt') and s['ids'] and re.search(r'(?i)talk|speak|start',s.get('text',''))]
        c2=[s for s in c if 'start' in s.get('text','').lower()]
        if c2 or c: start[q]=(c2 or c)[0]; picked.append((q,start[q]['ids'][0][2],start[q]['pt'],start[q].get('text','')[:75]))
SAFE=set(qh['quests'])|set(RFD.values())|{'SHIELD_OF_ARRAV'}
alias={}
def al(a,q): alias[N(a).lower()]=q
for q,n in qenum.items():
    n=N(n); al(n,q)
    if n.startswith('The '): al(n[4:],q)
    if n.endswith(' I') and n[:-2]+' II' in map(N,qenum.values()): pass
for a,q in {"rfd/cook":'ANOTHER_COOKS_QUEST',"rfd/goblins":'WARTFACE__BENTNOZE',"rfd/goblin":'WARTFACE__BENTNOZE',"rfd/dwarf":'MOUNTAIN_DWARF',"rfd/pirate":'PIRATE_PETE',"rfd/evil dave":'EVIL_DAVE',"rfd/lumbridge guide":'LUMBRIDGE_GUIDE',"rfd/lumbridge sage":'LUMBRIDGE_GUIDE',"rfd/skrach":'SKRACH_UGLOGWEE',"rfd/ogre":'SKRACH_UGLOGWEE',"rfd/sir amik varze":'SIR_AMIK_VARZE',"rfd/amik":'SIR_AMIK_VARZE',"rfd/monkey ambassador":'KING_AWOWOGEI',"rfd/monkey":'KING_AWOWOGEI',"rfd/awowogei":'KING_AWOWOGEI'}.items(): alias[a]='RECIPE_FOR_DISASTER__'+q
for a,q in {"dragon slayer i":'DRAGON_SLAYER_I',"restless ghost":'THE_RESTLESS_GHOST',"fairytale i":'FAIRYTALE_I__GROWING_PAINS',"fairytale ii":'FAIRYTALE_II__CURE_A_QUEEN',"romeo and juliet":'ROMEO__JULIET',"romeo & juliet":'ROMEO__JULIET',"priests in peril":'PRIEST_IN_PERIL',"garden of tranquility":'GARDEN_OF_TRANQUILLITY',"forgettable tale":'FORGETTABLE_TALE',"dig site":None,"golem":None,"feud":None,"fremmy trials":'THE_FREMENNIK_TRIALS',"observatory quest":'OBSERVATORY_QUEST',"barcrawl":None,"rag and bone man i":'RAG_AND_BONE_MAN_I',"mountain daughter":'MOUNTAIN_DAUGHTER',"desert treasure":None,"mage arena":None,"monkey madness i":'MONKEY_MADNESS_I',"graveyard":None,"red reef":'THE_RED_REEF',"fremennik trials":'THE_FREMENNIK_TRIALS',"tree gnome village":'TREE_GNOME_VILLAGE',"mudfoot's big adventure":'MUDFOOTS_BIG_ADVENTURE',"in aid of the myreque":'IN_AID_OF_THE_MYREQUE',"hand in the sand":'THE_HAND_IN_THE_SAND',"swan song":'SWAN_SONG',"making friends with my arm":'MAKING_FRIENDS_WITH_MY_ARM',"mourning's end part i":'MOURNINGS_END_PART_I',"mourning's end part ii":'MOURNINGS_END_PART_II',"desert treasure i":'DESERT_TREASURE_I',"desert treasure ii":'DESERT_TREASURE_II__THE_FALLEN_EMPIRE',"contact!":'CONTACT'}.items():
    if q is None: alias.pop(a,None)
    else: assert q in qenum,q; alias[a]=q
for a in ('the golem','the feud','the dig site','the graveyard'): assert a in alias or a=='the graveyard',a
QA=re.compile(r"(?<![\w/])("+'|'.join(re.escape(a) for a in sorted(alias,key=len,reverse=True))+r")(?![\w])(?!\s+(?:II|III|IV)\b)",re.I)
# ---------- NPCs
norm=lambda s:N(s).lower()
spawns=defaultdict(list)
for e in json.load(open(W+'npcspawns.json')):
    if e.get('name') and e['name']!='null': spawns[norm(re.sub('<.*?>','',e['name']))].append((e['id'],e['x'],e['y'],e['p'],e['name'],[a for a in e.get('actions') or [] if a]))
qnpc=defaultdict(list)
for s in qh['steps']:
    if s['kind'] in('NpcStep','NpcEmoteStep') and s.get('pt'):
        for k,i,n in s['ids']:
            if n: qnpc[norm(n)].append((i,s['pt'],s))
GENERIC=set("man woman guard rat cat dog cow chicken imp child monk bear farmer thief banker bob sailor captain pirate barbarian zombie skeleton ghost goblin wizard knight unicorn ram sheep duck spider scorpion bat wolf monkey ogre troll fairy dwarf gnome king queen duke prince general the kraken fire grain ali nature spirit juna trader crewmember cave bug mage of a fisherman hero tree bush crab cook tower rock bee swamp magic desert strange plant".split())
GENERIC|={'servant','butler','seer','boy','blue moon'}; GENERIC-={'juna','bob','kraken'}
cap=lambda n:re.sub(r"(^|\s)(\w)",lambda m:m.group(1)+m.group(2).upper(),n)
names={}
for n in set(spawns)|set(qnpc):
    if n in GENERIC or len(n)<3: continue
    names[n]=n
for a,b in {"lady of the lake":"the lady of the lake","aris maye":"aris","old dwarf":"an old dwarf","manni":"manni the reveller","olaf":"olaf the bard","king arthur":"king arthur","wise old man":"wise old man","trader stan":"trader crewmember","frank":"redbeard frank","ceril":"ceril carnillean","father urhney":"father urhney","sherlock":"sherlock","king awowogei":"awowogei","martin thwait":"martin thwait","dr harlow":"dr harlow","wyson":"wyson the gardener","straven":"straven","magic tutor":"magic combat tutor","brew'ma":"brew'ma","askeladden":"askeladden","brundt":"brundt the chieftain","peer the seer":"peer the seer","shopkeeper":"shop keeper","gypsy aris":"aris","duke":"duke horacio","captain dalbur":"captain dalbur"}.items():
    if b in spawns or b in qnpc: names[a]=b
NP=re.compile(r"(?<![\w])("+'|'.join(re.escape(a) for a in sorted(names,key=len,reverse=True))+r")(?:'s?)?(?![\w])",re.I)
ownspawn=lambda n:[s for s in spawns.get(n,[])]
def place(n,quests,h=None,last=False):
    if h:
        c=[(i,list(pt),st) for i,pt,st in qnpc.get(n,[])]+[(a[0],[a[1],a[2],a[3]],None) for a in spawns.get(n,[])]
        c=[(max(abs(z[1][0]-h[0]),abs(z[1][1]%6400-h[1]%6400)),j,z) for j,z in enumerate(c)]
        c=[z for z in c if z[0]<=130]
        inq=[z for z in c if z[2][2] and z[2][2]['q'] in quests]
        if inq or c: return min(inq or c,key=lambda z:(z[0]//12,z[1]))[2]
    if last:
        c=[z for z in qnpc.get(n,[]) if z[2]['q'] in quests[:1]]
        if c: return c[-1]
    return place0(n,quests)
def place0(n,quests):
    """(id,[x,y,p],qhstep) for an NPC name, using quest context first; None pt when ambiguous."""
    c=qnpc.get(n,[])
    for q in quests:
        for i,pt,s in c:
            if s['q']==q: return i,pt,s
    sp=ownspawn(n)
    if sp:
        a=sp[0]
        if all(abs(b[1]-a[1])<=25 and abs(b[2]-a[2])<=25 and b[3]==a[3] for b in sp): return a[0],[a[1],a[2],a[3]],None
        return None,None,None
    if c:
        i,pt,s=c[0]
        if all(abs(p[0]-pt[0])<=25 and abs(p[1]-pt[1])<=25 for _,p,_ in c): return i,pt,s
    return None,None,None
# ---------- items
item_ids={}
for const,(i,n) in ID['item'].items():
    if not n: continue
    if const.startswith('Cert') or const.startswith('CERT_') or const.startswith('PLACEHOLDER'): continue
    n=norm(re.sub('<.*?>','',n)); item_ids.setdefault(n,[]).append((i,const))
IT={"tribal totem":(1857,"Totem"),"water-filled vial pack":(11879,"Water-filled vial pack"),"wine":(1993,'Jug of wine'),"jug of wine":(1993,'Jug of wine'),"gp":(995,'Coins'),"coins":(995,'Coins'),"pot tab":None,"poh tab":(8013,'Teleport to house'),"falador tab":(8009,'Falador teleport'),"varrock tab":(8007,'Varrock teleport'),"chronicle":None}
def curated(step):
    out={}
    for x in maps[step].get('items',[]): out[norm(x['name'])]=(x['id'],x['name'])
    return out
allcur={}
for k in maps:
    for n,v in curated(k).items(): allcur.setdefault(n,v)
for n in ("chronicle",):
    if n in allcur: IT[n]=allcur[n]
def singular(w):
    w=norm(w)
    c=[w]
    if w.endswith('ies'): c.append(w[:-3]+'y')
    if w.endswith('ves'): c.append(w[:-3]+'f'); c.append(w[:-3]+'fe')
    if w.endswith('es'): c.append(w[:-2])
    if w.endswith('s'): c.append(w[:-1])
    m=re.match(r"(\w+?)(s|es) of (.+)$",w)
    if m: c+= [m.group(1)+' of '+m.group(3), m.group(1)+' of '+m.group(3).rstrip('s')]
    return c
NUM={'a':1,'an':1,'one':1,'two':2,'three':3,'four':4,'five':5,'six':6,'seven':7,'eight':8,'nine':9,'ten':10,'eleven':11,'twelve':12,'both':2}
def item_of(phrase,step):
    """Resolve 'three pots of flour' -> (id,name,qty) or None."""
    p=N(phrase).strip(' .:;()').strip()
    p=re.sub(r"\s*\((?:\d+|unnoted|noted|equip|equipped)[^)]*\)?$",'',p)
    p=re.sub(r'\([^)]*\)','',p).strip(); q=1;expl=False
    p=re.sub(r"^(?:and|then|also|buy|grab|take|get|collect|withdraw|bring|your|the|some|all your|at least|up to|about|another|extra|~)\s+",'',p,flags=re.I)
    p=re.sub(r"^(?:your|the|some|at least|another|extra|~)\s*",'',p,flags=re.I)
    m=re.match(r"(\d[\d,]*)(k?)x?\s+(.+)$",p,re.I)
    if m: q=int(m.group(1).replace(',',''))*(1000 if m.group(2) else 1);p=m.group(3);expl=True
    else:
        m=re.match(r"("+'|'.join(NUM)+r")\s+(.+)$",p,re.I)
        if m: q=NUM[m.group(1).lower()];p=m.group(2);expl=True
    p=re.sub(r"^(?:extra|noted|more|unnoted|spare|regular|empty|single|raw(?= raw)|full)\s+",lambda m:'' ,p,flags=re.I)
    if re.search(r'\b(set|sets|inventory|inventories|or)\b',p): return None
    cur=curated(step)
    for s in singular(p):
        if s in IT and IT[s]: return IT[s]+(q,expl)
        if s in cur: return cur[s]+(q,expl)
    for s in singular(p):
        if s in allcur: return allcur[s]+(q,expl)
    if re.fullmatch(r"(?:the )?(?:sword|legs|body|chest|bedroom|dining room|study|menagerie|workshop|kitchen|chapel|garden|parlour|costume room|portal chamber|throne room|dungeon|quest hall|skill hall|run|rune|runes|scroll|book|note|letter|page|cog|bar|gem|ring|map|quest|items?|food|boat|portal|egg|staff|lamp|xp|seeds?|herbs?|report|message|cart|carpet|potion|kitten|cat|rock|diary|clue|cape|bones?|teleports?)",norm(p)) and s not in cur: return None
    for s in singular(p):
        if s in item_ids and len({i for i,_ in item_ids[s]})==1: i=item_ids[s][0][0]; return (i,cap(s)[:1].upper()+s[1:],q,expl)
    return None
# ---------- places
PL={}
for f in('TeleportLocationData.java',):
    for m in re.finditer(r'"([^"]+)",(?: \d+,)? new WorldPoint\((\d+), (\d+), (\d+)\)',open(W+f).read()):
        PL.setdefault(norm(m.group(1)),[int(m.group(i)) for i in(2,3,4)])
for a,b in {'draynor':'draynor village','edgeville':'edgeville','ferox':'ferox enclave','lumbridge castle':'lumbridge','seers':'camelot bank',"seers village":'camelot bank',"seers' village":'camelot bank','wintertodt':'wintertodt camp','barbarian outpost':'barbarian assault','digsite':'digsite','dig site':'digsite','burthorpe':'burthorpe games room','yanille':'watchtower yanille','fenkenstrain':"fenkenstrain's castle",'waterbirth island':'waterbirth','grand tree':'grand tree','rogues den':'burthorpe games room',"piscarilius":"the fisher's flute (piscarilius)","port piscarilius":"the fisher's flute (piscarilius)",'hosidius':'lunch by the lancalliums (hosidius)','arceuus':'a dark disposition (arceuus)','al kharid':'al-kharid','duel arena':"emir's arena"}.items():
    if b in PL: PL[a]=PL[b]
for k in list(PL):
    if re.fullmatch(r'\d+|.*\(.*|barbarian|house.*|karamja|cemetery|khazard|cow field',k): PL.pop(k)
ANCH={'port sarim':'redbeard frank','brimhaven':'kangai mau','rimmington':'hetty','witchhaven':'caroline','taverley':'sanfew','goblin village':'general wartface','entrana':'high priest of entrana','rellekka':'brundt the chieftain','canifis':'malak','lletya':'arianwyn','pollnivneach':'ali the barman','nardah':'zahur','sophanem':'jex','shilo village':'yanni salika','keldagrim':'commander veldaban','tree gnome village':'king bolren','port khazard':'general khazard','musa point':'luthas',"mort'ton":'razmire keelgan','zanaris':'fairy nuff','barbarian village':'peksa','west ardougne':'jethick','aldarin':'moonrise','dorgesh-kaan':'ur-tag','mos le\'harmless':'bill teach','neitiznot':'mawnis burowgar','jatizso':'king gjuki sorvott iv','etceteria':'queen sigrid','miscellania':'king vargas','burgh de rott':'florin','meiyerditch':'old man ral','oo\'glog':'balnea','feldip hills':'rantz','bandit camp':'eblis','shantay pass':'shantay','piscatoris':'arnold lydspor','weiss':'boulder','auburnvale':'lunami',"land's end":'captain magoro','civitas illa fortis':'curator herminius','varlamore':'curator herminius','cam torum':'yarnio','prifddinas':'lord iorwerth','lunar isle':'oneiromancer','hosidius square':'vannah','shayzien':'lord shayzien','lovakengj':'lady vulcana lovakengj','grand exchange':'grand exchange clerk','ferox enclave':'ferox'}
for a,b in ANCH.items():
    sp=spawns.get(b) or [(0,)+tuple(p) for _,p,_ in qnpc.get(b,[])[:1]]
    if sp and a not in PL: PL[a]=[sp[0][1],sp[0][2],0]
    elif not sp: print('no anchor',a,b)
PL.pop('barrows',None)
PLX=re.compile(r"(?<!\w)("+'|'.join(re.escape(k) for k in sorted(PL,key=len,reverse=True))+r")(?!\w)",re.I)
def hint(t,pos):
    h=[m for m in PLX.finditer(re.sub(r'\b(?:until|up to)\b.*$','',t[:pos])) if m.group(1)[0].isupper()]
    return PL[h[-1].group(1).lower()] if h else None
PP=re.compile(r"\b(?:run|go|head|walk|teleport|travel|return|back|charter a ship|charter|get|visit|enter|tab)\b[^.,;]{0,30}?\b(?:to|in|into|at|visit|enter)?\s*(?:the |your )?("+'|'.join(re.escape(k) for k in sorted(PL,key=len,reverse=True))+r")(?!\w)",re.I)
SK='attack strength defence ranged prayer magic runecraft construction hitpoints agility herblore thieving crafting fletching slayer hunter mining smithing fishing cooking firemaking woodcutting farming sailing'.split()
SKRX='|'.join(SK)+'|runecrafting|wc|fm'
def skill(s): s=s.lower(); return {'runecrafting':'RUNECRAFT','wc':'WOODCUTTING','fm':'FIREMAKING'}.get(s,s.upper())
SKP=[(re.compile(r"\b(?:to|until|get|reach|hit|gets?|for|got)\b(?: you(?:'re| are| have)?)?(?: at least)?(?: to)?(?: at least)?(?: level)? (\d{2})(?:\+)? ("+SKRX+r")\b",re.I),1,2),
     (re.compile(r"\btrain ("+SKRX+r")\b[^.,;]{0,25}?\bto (?:at least )?(?:level )?(\d{2})\b",re.I),2,1)]
VERB=r"(start and complete|start and finish|start and continue|start|begin|complete|finish|finishing|completing|do|continue and complete|continue|continuing|resume|progress|progressing|starting)"
IMP=re.compile(r"^(?:now |then |next,? |also,? |again,? |lastly,? |optional(?:ly)?:? |when(?:ever)?[^,]{0,70}, |after[^,]{0,70}, |once[^,]{0,70}, |while[^,]{0,70}, |before[^,]{0,70}, |at some point |on any[^,]{0,70}, |during[^,]{0,90}, |using[^,]{0,90}, |with[^,]{0,60}, |if necessary,? |for the next[^,]*, |as you[^,]*, |in there, |\(?poh\)? )*(?:(?:make sure to|remember to|don't forget to|optionally) )?(\w+)",re.I)
ACT=set("""grab buy talk speak go run head return start complete continue finish do take teleport walk travel bank withdraw deposit bring use collect get make craft cook smelt smith fletch fish mine chop cut burn kill steal pickpocket enter leave exit climb dig search open pick plant harvest check pay move give place put charter build visit train swap equip wear cast enchant break fill turn read drop sell trade claim drink eat board ride fairy minigame home house chronicle games dueling ring castle ardougne fishing clan soul digsite draynor varrock lumbridge falador camelot fenkenstrain salve blast resume progress unlock hop show save catch hunt mount shear spin string add prepare heat clean cross attempt perform pray set store hand interact inspect fight defeat steal restore recharge charge lap boost repair free obtain upgrade note:x stay blackjack loot assemble combine attach alch toggle rebank reset join tag play pull squeeze step shoo remove destroy reclaim release feed feather cancel squeeze browse meet ask tell exchange purchase hire swim crack crush grind mix snipe boil burthorpe kharedst's telegrab wash weave smash turn deliver light run-around pickpocketing necklace apply""".split())-{'x'}
NOTE=re.compile(r"^(?:note\b|you |if |this |it |it's |there |these |those |the |at this|at level|for |in actuality|do not |don't |we |remember that|that |some |most |none |all |each |every |keep in mind|make sure you have|from here|from now|method:|example)",re.I)
OPT=re.compile(r"^(?:optional|optionally|alternatively|\(optional|if you )",re.I)
# ---------- live quest guides and stop points
G=json.load(open(W+'quest_guides.json')); stops=[]
STOPW=set("the a an to of in on at for and or then with your you it is as up until till step where need have has go visit talk speak spoken quest from into out his her their them get got take will be are this that after before again part point when can must do done start continue progress complete by via back return use".split())
def toks(x): return [w for w in re.findall(r"[A-Za-z][A-Za-z']+",N(x).replace("'s",'')) if len(w)>2 and w.lower() not in STOPW]
def stem(w): w=w.lower(); return re.sub(r'(?:ing|ed|es|s)$','',w) if len(w)>4 else w
def stage_words(q):
    if '_w' not in G[q]:
        G[q]['_w']=[]
        for st_ in G[q]['stages']:
            ws=set()
            for z in st_['steps'][-1:]+[z for z in st_['steps'][:-1]]: ws|={stem(w) for w in toks(z.get('text',''))}|{stem(w) for d in z.get('items',[]) for w in toks(d['name'])}
            last={stem(w) for z in st_['steps'][-1:] for w in toks(z.get('text',''))}
            G[q]['_w'].append((st_['at'],ws,last))
    return G[q]['_w']
def stage_find(phrase,q):
    """index range (i,j) of the one contiguous run of stages the phrase describes, else None"""
    sw=stage_words(q); qn={stem(w) for w in toks(qenum.get(q,''))}
    ws={stem(w) for w in toks(phrase)}-qn; proper={stem(w) for w in toks(phrase) if w[0].isupper()}-qn
    df={w:sum(w in a for _,a,_ in sw) for w in ws}
    ws={w for w in ws if 0<df[w]<=max(3,len(sw)*0.34)}
    if not ws: return None
    best=[]
    for i,(at,a,last) in enumerate(sw):
        k=ws&a; sc=sum((2.0 if w in proper else 1.0)*(1.0 if w in last else .7)/df[w]**.5 for w in k)
        best.append((sc,len(k),bool(k&proper)))
    top=max(b[0] for b in best)
    hit=[i for i,b in enumerate(best) if b[0]>=top*.8 and b[0]>0]
    if hit[-1]-hit[0]!=len(hit)-1: return None               # described in several separate places
    b=best[hit[0]]
    if not(b[2] or b[1]>=2): return None
    return hit[0],hit[-1]
UNT=re.compile(r"\b(until after|until|till|up to(?: and including)?|to the (?:step|point|part)|to where)\b\s*(.*)",re.I)
AFTER=re.compile(r"\b(?:have|has|you've|you) (?:just )?(?:spoken|talked|got|gotten|obtained|received|visited|collected|completed|finished|killed|made|read|given|planted|the )|^after|until after|\byou (?:get|obtain|receive|collect|have the|have access)\b|^(?:the )?(?:very )?first",re.I)
def stop(q,clause,whole):
    """progress value at which the guide wants to stop, or None"""
    if q not in G: return None
    m=UNT.search(clause); st_=G[q]['stages']
    if m:
        ph=re.split(r"(?<=\w)[;]|, (?:then|and|make|bank|use|keep|teleport|run|go|start|continue|speak|grab|buy)\b| - ",m.group(2))[0]
        f=stage_find(ph,q)
        if not f: return None
        after=bool(AFTER.search(ph) or AFTER.search(m.group(0)[:40])) and not re.search(r"\b(?:need|have|has|asked|told|sent|supposed) to\b|\bwhere you (?:visit|go)\b|\bare sent\b",ph)
        i=f[1]+1 if after else f[0]
    else:
        f=stage_find(whole,q)
        if not f: return None
        i=f[1]+1
    if i>=len(st_) or st_[i]['at']<=0: return None
    return st_[i]['at']
stats=Counter(); out=[]; missing=[]
handm=defaultdict(list)
for c in hand: handm[c['step']].append(norm(c['match']))
def uniq(step,i,ss):
    t=re.sub(r'\s+',' ',ss[i]['t']).strip()
    low=[re.sub(r'\s+',' ',x['t']).lower() for x in ss]
    ws=t.split(' ')
    for n in range(min(5,len(ws)),len(ws)+1):
        m=' '.join(ws[:n])
        if sum(m.lower() in l for l in low)==1: return m
    return None
# Actual quest-givers where Quest Helper's first NPC step is a later character.
GIVER={'ANOTHER_SLICE_OF_HAM':'ur-tag','DARKNESS_OF_HALLOWVALE':'veliaf hurtz','DEATH_TO_THE_DORGESHUUN':'mistag','THE_EYES_OF_GLOUPHRIE':'brimstail','FORGETTABLE_TALE':'commander veldaban','THE_GREAT_BRAIN_ROBBERY':'brother tranquility','HOLY_GRAIL':'king arthur','THE_LOST_TRIBE':'sigmund','RAG_AND_BONE_MAN_II':'odd old man','RECRUITMENT_DRIVE':'sir amik varze','SCORPION_CATCHER':'thormac','TAI_BWO_WANNAI_TRIO':'timfraku','TREE_GNOME_VILLAGE':'king bolren','UNDERGROUND_PASS':'king lathas','WANTED':'sir tiffy cashien','LAND_OF_THE_GOBLINS':'grubfoot','JUNGLE_POTION':'trufitus','THE_QUEEN_OF_THIEVES':'tomas lawry','THE_GRAND_TREE':'king narnode shareen'}
for q,g in GIVER.items():
    c=[z for z in qnpc.get(g,[]) if z[2]['q']==q]; sp=spawns.get(g,[])
    surf=[z for z in c if z[1][1]<5000]; best=(surf or c or [None])[0]
    if q=='THE_GRAND_TREE': best=None
    if best: start[q]=dict(kind='NpcStep',ids=[['NpcID',best[0],next(n for _,_,n in best[2]['ids'] if n)]],pt=best[1],dlg=best[2]['dlg'])
    elif sp:
        o=min(sp,key=lambda z:(z[2]>5000,z[3])); start[q]=dict(kind='NpcStep',ids=[['NpcID',o[0],o[4]]],pt=[o[1],o[2],o[3]],dlg=c[0][2]['dlg'] if c else [])
    else: start[q]=dict(kind='NpcStep',ids=[],pt=None,dlg=[]); print('giver not placed',q,g)
    if '-v' in sys.argv: print('GIVER',q,start[q]['ids'],start[q]['pt'])
for q in qenum:
    if q.startswith('RECIPE_FOR_DISASTER__') and q!='RECIPE_FOR_DISASTER__ANOTHER_COOKS_QUEST' and 'CULINAROMANCER' not in q:
        SPOT[q]='inspect them in the Lumbridge Castle dining room'; start[q]=dict(kind='Spot',ids=[],pt=[3213,3221,0],dlg=[])
def area(pt,r=5): return {'x':pt[0],'y':pt[1],'plane':pt[2],'radius':r}
def dlg(s): 
    out=[]
    for d in (s or {}).get('dlg',[]):
        d=d.replace("\\'","'").replace('\\"','"')
        if d.strip() and d not in out: out.append(d)
    return out
qsteps=defaultdict(list)
begun=set(); notes=[]
ALLNPC={}
for n_ in set(spawns)|{norm(v[1]) for v in ID['npc'].values() if v[1]}:
    if len(n_)>2: ALLNPC[n_]=n_
def npc_kind(w):
    w=norm(w).strip(' .')
    for z in singular(w)+[re.sub(r'men$','man',w)]:
        if z in ALLNPC: return z
SIDE=re.compile(r"\W*(?:and |then |also )*(?:(?:adding|open|opening|fletch|fletching|cut|cutting|make|making|turn|turning)\b.*\b(?:as|while) you (?:move|run|walk|go)\b|(?:fletching|adding) |restore your (?:run|prayer)|restoring your|hop(?:ping)?\b|make sure (?:to (?:keep|save|leave|have|bring|wear|not)|you)|be careful|don't|do not|keep\b|save\b|eat\b|depositing\b|leave \w+ (?:\w+ ){0,4}in the bank|swap(?:ping)? (?:back )?to the \w+ spellbook|wear(?:ing)?\b|equip(?:ping)?\b|destroy|rebank|drop\b|preferably|optionally|unless|which\b|this\b|at some point|note\b)",re.I)
GAIN=re.compile(r"\b(?:put(?:ting)?|use|using) (?:the|your|its|all)? ?(?:\w+ )?(?:xp ?|lamps?|lamp\(s\)|reward )+(?:\w+ )?on (?:your )?("+SKRX+r")\b|\blamp(?:s|ing)? (?:on )?("+SKRX+r")\b|\bxp on ("+SKRX+r")\b",re.I)
MAKE=r"make|craft|smith|catch|mine|chop|steal|obtain|fish"
STACK=re.compile(r"(?:rune|arrow|bolts?|nails?|feather|coins|seed|dart|knife|card|bait|shaft|spore|tar|dust|essence|ticket|token|ash|cannonball|tips?|heads?|chinchompa|scale|shard)s?$",re.I)
def have(its):
    """HAS_ITEMS, or OWNS_ITEMS (bank counts too) when the amount cannot be carried"""
    big=[z for z in its if z.get('qty',1)>27 and not STACK.search(z['name'])]
    return [{'type':'OWNS_ITEMS' if big or sum(z.get('qty',1) for z in its if not STACK.search(z['name']))>28 else 'HAS_ITEMS'}]
CLAUSE=re.compile(r",|;|\bthen\b|\band (?=(?:"+'|'.join(sorted(ACT-{'x','ring','home','house','fishing','games'}))+r"|have)\b)",re.I)
def side(c): return bool(SIDE.match(c)) or bool(re.match(r"\W*(?:and |then )?(?:using|bringing|taking|if|when|while|after|once)\b",c,re.I)) and not re.search(r"\b(?:buy|grab|talk|speak|use|run|take|go|get|collect|make|kill|do|fill|finish|return|bank|smith|mine|chop|pick)\b",c,re.I)
def clauses(t):
    p=0; o=[]
    for m in CLAUSE.finditer(t): o.append((p,m.start())); p=m.end()
    o.append((p,len(t))); return [(a,b) for a,b in o if t[a:b].strip(' .')]
ACT|=set("recruit sail dock chart superglass imbue identify have score assign cash tan accept sip repeat follow superheat carry wait log tele camp eat hang knife-log slap required recommended stop postpone kharedst's keep".split())
SUBJ=re.compile(r"^(?:\(?note|tl;dr|eat your food|you |you'|this |it |it's |there |these |those |that |the |we |they |he |some |most |none |all of |each |every |in actuality|for example|for reference|remember that|just |a |an |https?:|:|\(|levels? |warning|maintain |as (?:per|an|many)|about |on average|at (?:this|least|level)|in (?:general|particular|my)|previously|generally|from (?:now|here|this)|if you want|see |another is |shortly after )",re.I)
CL=re.compile(r"(?:^|[,;:.] |\bthen |\band |\bor )(?:then |and |also |to )?([A-Za-z']+)")
def is_note(t):
    """True only when the line clearly gives no instruction."""
    if re.match(r'[a-z]|\d[\d,.k]* |\d{6,}',t) or len(re.findall(r'[A-Za-z]{3,}',t))<1 or re.match(r'\S+\.(?:png|txt)',t): return not re.search(r'\band (?:continue|do|start|complete|run|kill)\b',t)
    w=IMP.match(t)
    if w and w.group(1).lower() in ACT and not SUBJ.match(t): return False
    did=any(m.group(1).lower() in ACT and m.group(1).lower() not in('have','use','required','recommended','light','show','home','house','games','fishing','ring','castle','draynor','salve','search','make','fight','boost') for m in CL.finditer(t))
    if re.match(r"(?:if|when|whenever|once|after|before|while|along|during|on|with|using|as you|for the next|next|now|optional\w*|alternatively|required|recommended)\b",t,re.I): return not did
    if SUBJ.match(t): return not re.search(r"\b(?:make sure|now (?:go|do|run|bank|grab|buy)|do it now|don't forget)\b",t,re.I) or bool(re.match(r"(?:note|tl;dr)",t,re.I))
    return not did
# read by hand: these look like notes but tell the player to do something
FORCE={('1.3.5',1),('1.3.21',6),('1.4.2',3),('1.4.2',5),('1.4.25',3),('1.4.29',13),('2.1.1',6),('2.1.6',5),('2.1.18',5),('2.1.26',1),('2.1.26',7),('2.1.35',7),('2.1.36',2),('2.2.5',6),('2.2.11',2),('2.2.18',2),('2.2.27',21),('2.2.32',23),('2.2.33',4),('2.2.38',7),('2.3.14',7),('3.1.1',0),('3.1.7',27),('3.1.14',6),('3.2.2',11),('3.2.7',13),('3.2.12',4)}
def note_at(k,i,t): return (k,sent[k][i]['i']) not in FORCE and is_note(t)
def skip(k,i,ss,why):
    m=uniq(k,i,ss)
    if m: notes.append({'step':k,'match':m})
    stats[why]+=1
for k,ss in sent.items():
    multi=len(ss)>1; nbul=[x for x in ss if x['i']>=0]
    ctx=[]                                       # quests mentioned so far in the step, newest first
    for i,x in enumerate(ss):
        t=N(x['t']).strip(); full=t
        t=re.sub(r'\([^()]*\)',lambda z:' '*len(z.group()),t)
        qs=[(m.start(),m.end(),alias[m.group(1).lower()]) for m in QA.finditer(t)]
        qs=[(a,b,q) for a,b,q in qs if t[a].isupper() or t[a:a+3].lower()=='rfd' or re.match(r'(?:a|the) [A-Z]',t[a:])]
        for _,_,q in qs:
            if q in ctx: ctx.remove(q)
            ctx.insert(0,q)
        if x['i']<0 and multi: stats['nobox']+=1; continue
        if any(m in norm(x['t']) for m in handm[k]): stats['hand']+=1; begun|={q for _,_,q in qs}; continue
        if re.match(r"TL;DR|Eat your food",t): skip(k,i,ss,'note'); continue
        opt=bool(OPT.match(full)); w=IMP.match(t)
        act=w and w.group(1).lower() in ACT
        ev=[]
        # quests
        for a,b,q in qs:
            pre=t[:a]; tail=t[b:b+75]
            vm=[m for m in re.finditer(r"\b"+VERB+r"\b",pre,re.I)]
            if re.search(r"\b(?:for|after|before|once|during|requires?|of|by|used in|until after)\s+(?:the |completing |starting |finishing |completion of |doing |step of )?$",pre,re.I) and not re.search(r"rest of (?:the )?$",pre):
                if re.search(r"\bfor (?:the )?$",pre) and act and re.match(r"(?:dig|talk|speak|go|head|run|return|visit|search|give|enter|kill)\b",w.group(1),re.I) and q in begun and stop(q,'',re.split(r"[;]",t[:a])[-1]): ev.append((a,'quest','for',q))
                continue
            if not vm:
                if re.match(r"\s*(?:up to|until|to the)\b",t[b:]): ev.append((a,'quest','progress',q))
                continue
            v=vm[-1]; gap=re.sub(r'\s+',' ',pre[v.end():])
            if len(gap)>90 or re.search(r"[.;]| for | get | grab | buy | collect | talk | speak | have ",gap+' ') and len(gap)>25: continue
            if re.search(r"\b(?:don't|not|before|after|if you|haven't|have you|you)\s+(?:\w+\s)?$",pre[:v.start()],re.I): continue
            if re.search(r'\b(?:enter|leave|exit|visit)\b',gap): continue
            verb=v.group(1).lower()
            nxt=N(ss[i+1]['t']).strip() if i+1<len(ss) else ''
            part=re.match(r"[^.]{0,30}?\b(?:up to|until|till|to the (?:step|point|part)|step where|only the|only|the very)\b",tail,re.I) and not re.match(r"[^.]{0,30}?[,;]",tail)
            part=part or bool(re.match(r'(?:up to|until|till)\b',nxt) and t[b:].strip(' .!')=='')
            if verb.startswith(('start and c','start and f','do','complete','finish','continue and')) and 'continue' not in verb.split(' and ')[-1] and not part: kind='complete'
            elif verb.startswith(('start','begin')) or (verb=='do' and part): kind='start'
            else: kind='progress'
            ev.append((a,'quest',kind,q))
        # "continue the quest" / "complete this quest" means the one mentioned last
        for m_ in re.finditer(r"\b(continue|resume|progress|complete|finish) (?:the|this) quest\b",t,re.I):
            q_=next((q for q in ctx if q not in [z[2] for z in qs if z[0]>m_.start()]),None)
            if q_ and not any(e[1]=='quest' and e[3]==q_ for e in ev) and not re.search(r"\b(?:after|before|if|once|when)\b[^,]*$",t[:m_.start()],re.I):
                ev.append((m_.start(),'quest','complete' if m_.group(1).lower() in('complete','finish') else 'progress',q_))
        # npcs
        seen=set()
        for m in NP.finditer(t):
            nm=names[m.group(1).lower()]
            if not m.group(1)[0].isupper() or any(a<=m.start()<b for a,b,_ in qs): continue
            pre=t[max(0,m.start()-60):m.start()]
            vb=re.search(r"\b(talk|speak|talking|speaking|return|go|back|give|pay|buy|sell|trade|visit|have|ask|get|tell|show|see|from|hand|with|to|at|pickpocket|kill|fight|defeat|by)\b[^.;]{0,55}$",pre,re.I)
            if not vb or re.match(r' (?:Inn|Pub|Bar|Store|Shop|quest|teleport)',t[m.end():]): continue
            if nm in PL or m.group(1).lower() in PL or nm in item_ids and not re.search(r'(talk|speak) (to|with) $',pre): continue
            talk=re.search(r"\b(?:talk(?:ing)? (?:to|with)|speak(?:ing)? (?:to|with)|return to|back to)\b(?: (?:the|a|an|wizard|king|brother|sir|captain|father))* $",pre,re.I) or re.search(r"\b(?:talk(?:ing)? (?:to|with)|speak(?:ing)? (?:to|with))\b[^.;]*(?:,| and|, and|, then) (?:the )?$",t[:m.start()],re.I) and not re.search(r"\b(?:give|buy|take|enter|exit|run|go|head|side|kill|teleport|get)\b",t[:m.start()][-60:],re.I)
            if nm in seen: ev.append((m.start(),'again',nm,None)); continue
            if talk and re.search(r"\b(?:until|till|except|before|up to|need to|have to|sent to|told to)\b[^,;]*$",t[:m.start()],re.I): continue
            seen.add(nm); ev.append((m.start(),'npc','talk' if talk else 'at',nm))
        # skills
        for rx,l,s in SKP:
            for m in rx.finditer(t):
                if re.search(r"\b(?:if|need|require[sd]?|assum|should have|you have|haven't|past|above|below|unless)\b[^.]{0,40}$",t[:m.start()],re.I): continue
                if not any(e[1]=='skill' and e[2]==skill(m.group(s)) for e in ev): ev.append((m.start(),'skill',skill(m.group(s)),int(m.group(l))))
        # item lists
        for m in re.finditer(r"\b(grab(?:bing)?|buy(?:ing)?|take|withdraw|collect(?:ing)?|bring|pick up|get)\b(?! (?:the \w+ to|to|a haircut|from|out|sent|back|teleported))(.*?)(?=(?:\.\s|\.$|;|:|$)|\b(?:then|before|and (?:run|go|head|talk|speak|teleport|take the|return|start|continue|complete|use|make|enter|exit|leave|walk|climb|get told|do|give|kill|fill|put|progress|bank|wear|cook|spin|speak|light|return|open|burn|turn|equip|break|mine|charter|deposit|place|drop)|, (?:run|go|head|talk|speak|teleport|return|start|continue|complete|use|make|enter|exit|leave|walk|climb|do|give|kill|fill|put|progress|bank|wear|check|buy|grab|collect|take|visit|spin|steal|cook|cross|browse|pay|steal|turn|break|mine|then|build|move|as |if |from |along|equip|charter|deposit|sell|fish|cut|chop|burn)\b))",t,re.I):
            body=m.group(2)
            body=re.sub(r"\b(?:from|at|in|while|if|as|for|near|off|out of|by|on|when|until|so|which|that|since|because|north\w*|south\w*|east|west|along the way|per world|with)\b.*$",'',re.sub(r'\([^)]*\)?','',body),flags=re.I)
            parts=[p for p in re.split(r",|\band\b|\bplus\b|\+|\balong\b",body) if p.strip(' .')]
            res=[item_of(p,k) for p in parts]
            got=[r for r in res if r]
            if not got: continue
            verb={'grabbing':'grab','buying':'buy','collecting':'collect'}.get(m.group(1).lower(),m.group(1).lower()); own=re.match(r"\s+(?:your|all your)\b",body,re.I) or verb in('withdraw','bring') or (verb=='grab' and (len(parts)>=3 or re.match(r'\s+(?:coins|gp)\b',body,re.I)) and not re.search(r'\b(?:from|spawn|along the way)\b',m.group(2))) or (verb in('grab','take') and re.search(r"\bbank\b",t[:m.start()],re.I))
            ev.append((m.start(),'items',{'verb':verb,'bank':bool(own),'full':len(got)==len(parts)},got))
        # ---- things the plugin can watch for: diary tasks, kills, banking, lamps, products, arriving somewhere
        cls_=clauses(t); nd=0
        for ca,cb in cls_:
            ct=full[ca:cb] if len(full)==len(t) else t[ca:cb]; tt=t[ca:cb]; inside=[e for e in ev if ca<=e[0]<cb]
            if side(tt) and len(cls_)>1: continue
            dm=re.search(r"\bfor (?:the |a )?(?:\w+ ){0,3}diary\b|\bdiary step\b|\(diary\)",ct,re.I)
            if dm and not re.search(r"\b(?:reward|claim|collect the|later|finish|complete the)\b",ct,re.I) and not any(e[1] in('quest','npc') and e[2]!='at' for e in inside):
                nd+=1; ev=[e for e in ev if not(ca<=e[0]<cb and e[1]=='items')]
                ev.append((ca+1,'diary',ct.strip(' .'),nd)); continue
            if any(e[1]!='again' and e[2]!='at' for e in inside): continue
            km=re.match(r"\W*(?:and |then |also )*(?:go |run \w+ )?(?:and )?kill(?:ing)? (?:(\d+|an?|one|two|three|four|five|six|the) )?([A-Za-z' -]+?)(?= (?:for|in|at|on|with|to|and|along|near|from|during|using|outside|while|until|by|if|\()|\W*$)",tt,re.I)
            if km and re.search(r'\w',km.group(2)) and not re.search(r'\band (?:the|a|an|one|two|three|\d+)\b',tt[km.end():]):
                q_=(km.group(1) or '').lower(); nk=npc_kind(re.sub(r"^(?:level \d+ |aggressive )",'',km.group(2)))
                n_=int(q_) if q_.isdigit() else NUM.get(q_,1 if q_=='the' or (nk and nk==norm(km.group(2))) else 0)
                if nk and n_: ev.append((ca+1,'kill',n_,nk)); continue
            gm=GAIN.search(tt)
            if gm: ev.append((ca+1,'gain',skill(next(g for g in gm.groups() if g)),ct.strip(' .'))); continue
            mk=re.match(r"\W*(?:and |then |also )*(?:"+MAKE+r")\s+(.*)$",tt,re.I)
            if mk and not re.search(r'\binto\b',tt):
                body=re.sub(r"\b(?:from|at|in|while|if|as|for|near|on|when|until|so|which|that|with|using|into|out|to|along|inside|outside|by|per|before|after)\b.*$",'',mk.group(1),flags=re.I)
                parts=[z for z in re.split(r"\band\b|\bor\b|\+",body) if z.strip(' .')]
                res=[item_of(z,k) for z in parts]
                if parts and all(res):
                    for na,nb in cls_[cls_.index((ca,cb))+1:]:          # "make A, B and C": the rest of the list
                        more=[item_of(z,k) for z in re.split(r"\band\b",t[na:nb]) if z.strip(' .')]
                        if re.match(r"\W*(?:and )?(\w+)",t[na:nb]).group(1).lower() in ACT or not more or not all(more): break
                        res+=more
                    ev.append((ca+1,'items',{'verb':'make','bank':False,'full':True,'say':ct.strip(' .')},res)); continue
            if re.match(r"\W*(?:and |then |also )*(?:bank\b(?! (?:to|via|at least|up to))|deposit all|deposit\b.*\b(?:bank|box))",tt,re.I) or re.match(r"\W*(?:(?:go|run|return|head|teleport|travel)\b[^.]*\bbank)\W*$",tt,re.I): ev.append((ca+1,'bank',ct.strip(' .'),None)); continue
            if (ca,cb)==cls_[-1]:
                w_=IMP.match(tt.strip()); w_=w_ and w_.group(1).lower()
                hits=[z for z in PLX.finditer(re.sub(r"\b(?:until|up to|because|so|for|from)\b.*$",'',tt)) if z.group(1)[0].isupper()]
                if hits and re.search(r'\b(?:to|into|teleport)\b',tt) and not re.match(r'\W*(?:grab|run artefacts)',tt,re.I) and (not any(e[1] in('npc','quest') for e in inside) and not re.search(r'\bfor (?:the )?[A-Z]',tt) and (w_ in('run','go','head','walk','teleport','travel','return','fairy','minigame','home','chronicle','house','take','charter','dock','sail','exit','castle','dueling','games','fenkenstrain','blast','draynor','salve','digsite','kharedst\'s','pest') or re.search(r'\bteleport\b',tt,re.I))): ev.append((ca+1,'go',ct.strip(' .'),PL[hits[-1].group(1).lower()]))
        if any(e[1]=='items' and e[2]['bank'] for e in ev): ev=[e for e in ev if e[1]!='bank']      # the withdraw part already sends you to the bank
        begun|={e[3] for e in ev if e[1]=='quest'}
        ev.sort(key=lambda e:e[0])
        merged={}
        for z1,z2 in zip(ev,ev[1:]):
            if z1[1]=='npc' and z1[2]=='talk' and z2[1]=='quest' and z2[2] in('start','complete') and re.search(r"^[^,;.]{0,40}?\bto (?:re)?(?:start|begin|complete|finish)\b[^,;.]{0,12}$",t[z1[0]+len(z1[3])-2:z2[0]],re.I): merged[z2[0]]=z1[3]; merged[z1[0]]=None
        drop={k_ for k_,v_ in merged.items() if v_ is None}
        if note_at(k,i,t) and not (ev and not NOTE.match(t)): skip(k,i,ss,'note'); continue
        if note_at(k,i,t) and not ev: skip(k,i,ss,'note'); continue
        if note_at(k,i,t) and re.match(r"^(?:note|you |if |this |it |there |the |these |do not|don't )",t,re.I) and not any(e[1] in('quest','npc') for e in ev): skip(k,i,ss,'note'); continue
        m=uniq(k,i,ss)
        if not m: stats['nomatch']+=1; missing.append((k,i,t)); continue
        stages=[]; soft_t=[];soft_a=None;soft_i=[]
        def add(c): stages.append(dict(step=k,match=m,**c))
        for a,ty,p,v in ev:
            if a in drop: continue
            if ty=='quest':
                n=N(qenum[v]); st=start.get(v); tg={}
                if st and st.get('ids') and st['kind']=='NpcStep': tg['targets']=[{'type':'NPC','name':st['ids'][0][2],'id':st['ids'][0][1]}] if st['ids'][0][2] else []
                if st and st.get('pt'): tg['area']=area(st['pt'])
                if dlg(st): tg['dialogOptions']=dlg(st)
                if not tg.get('targets'): tg.pop('targets',None)
                if merged.get(a):
                    v2=merged[a]; nid,pt,s=place(v2,[v],hint(t,a),p=='complete')
                    disp=spawns[v2][0][4] if v2 in spawns else cap(v2)
                    tg=dict(targets=[dict({'type':'NPC','name':disp},**({'id':nid} if nid else {}))])
                    if pt: tg['area']=area(pt)
                    d_=dlg(s) if p=='complete' else (dlg(s) or dlg(st))
                    if d_: tg['dialogOptions']=d_
                    st={'ids':[(0,0,disp)]}
                    if p=='complete' and v in SAFE:
                        add(dict(text=f"Talk to {disp} to finish {n}.",**tg,**guide,conditions=[{'type':'QUEST_COMPLETE','quest':v}])); continue
                guide={'guide':v} if v in G and v in SAFE else {}
                if v in SAFE and v in G and (p in('progress','for') or p=='start' and UNT.search(t[a:]) and not re.search(r"\b(?:and|then)\b.{0,12}\b(?:start|continue|do|complete)\b",t[a:UNT.search(t[a:]).start()+a])):
                    nx=next((e[0] for e in ev if e[1]=='quest' and e[0]>a),len(t)); cl_=t[a+len(n)-1:nx] if p!='for' else ''
                    V_=stop(v,cl_,t[max([e[0] for e in ev if e[1]=='quest' and e[0]<a] or [0]):a])
                    if p=='start': add(dict(text=f"Start {n}.",**tg,**guide,conditions=[{'type':'QUEST_STARTED','quest':v}]))
                    um=UNT.search(cl_); ph=re.split(r"[;]|, (?:then|and|bank|teleport|run|go|start|continue|speak|grab|buy)\b",um.group(0))[0].strip(' .,') if um else ''
                    ph=re.sub(r'\s+',' ',ph)
                    d_=dict(text=f"Continue {n} {ph}.".replace(' .','.') if ph else f"Continue {n}: {full[0].lower()+full[1:]}" if len(full)<160 else f"Continue {n}.",**guide)
                    if V_: d_['conditions']=[{'type':'QUEST_PROGRESS','quest':v,'level':V_}]
                    stops.append((k,n,V_,ph or full[:110])); add(d_); continue
                if v not in SAFE: 
                    soft_t+=tg.get('targets',[]); soft_a=soft_a or tg.get('area'); continue
                if p in('start','complete'):
                    who=st['ids'][0][2] if tg.get('targets') else None
                    add(dict(text=f"Start {n}"+(f": talk to {who}." if who else f": {SPOT[v]}." if v in SPOT else '.'),**tg,**({} if merged.get(a) else guide),conditions=[{'type':'QUEST_STARTED','quest':v}]))
                if p=='complete':
                    add(dict(text=f"Complete {n}."+('' if guide else ' Turn on Quest Helper for the walkthrough.'),**guide,conditions=[{'type':'QUEST_COMPLETE','quest':v}]))
            elif ty=='npc':
                if any(e[1]=='quest' and e[2] in('progress','for') and e[3] in G and 0<e[0]-a<90 for e in ev) and p=='talk': continue
                qq=[q for _,_,q in qs]+[q for q in ctx if q not in [z for _,_,z in qs]]
                nid,pt,s=place(v,qq,hint(t,a))
                disp=(spawns[v][0][4] if v in spawns else next(n for q_ in [qnpc[v][0][2]] for _,_,n in q_['ids'] if norm(n)==v))
                T={'type':'NPC','name':disp}
                if nid: T['id']=nid
                if p=='talk':
                    # a talk stage right after "start quest" with the same NPC is already covered
                    if any(c.get('targets') and c['targets'][0]['name']==disp and c['conditions'][0]['type']=='QUEST_STARTED' for c in stages) or \
                       any(e[1]=='quest' and e[2] in('start','complete') and start.get(e[3]) and start[e[3]].get('ids') and start[e[3]]['ids'][0][2]==disp for e in ev): continue
                    c=dict(text=f"Talk to {disp}.",targets=[T]); 
                    if pt: c['area']=area(pt)
                    if s and dlg(s): c['dialogOptions']=dlg(s)
                    c['conditions']=[{'type':'TALKED_TO','npc':disp}]; add(c)
                else:
                    soft_t.append(T); soft_a=soft_a or (area(pt) if pt else None)
            elif ty=='skill':
                add(dict(text=full,conditions=[{'type':'SKILL_LEVEL','skill':p,'level':v}]))
            elif ty=='diary':
                pm=PP.search(p); add(dict(text=p[0].upper()+p[1:]+'.',**({'area':area(PL[pm.group(1).lower()],10)} if pm else {}),conditions=[{'type':'DIARY_TASK','level':v}]))
            elif ty=='kill':
                nid,pt,_s=place(v,[],hint(t,a)); dn=spawns[v][0][4] if v in spawns else cap(v)
                add(dict(text=f"Kill {p} x {dn}." if p>1 else f"Kill {dn}.",targets=[{'type':'NPC','name':dn}],**({'area':area(pt)} if pt else {}),conditions=[{'type':'KILLED','npc':dn,'level':p}]))
            elif ty=='gain':
                add(dict(text=v[0].upper()+v[1:]+'.',conditions=[{'type':'XP_GAINED','skill':p}]))
            elif ty=='bank':
                h_=hint(t,a+len(p)); add(dict(text=p[0].upper()+p[1:]+'.',**({'area':area(h_,10)} if h_ else {}),conditions=[{'type':'BANK_OPENED'}]))
            elif ty=='go':
                add(dict(text=p[0].upper()+p[1:]+'.',area=area(v,30),conditions=[{'type':'AT_AREA'}]))
            elif ty=='items' and p['verb']=='make':
                its=[]
                for iid,nme,q,_ in v:
                    if not any(z['id']==iid for z in its): its.append(dict({'id':iid,'name':nme},**({'qty':q} if q>1 else {})))
                add(dict(text=p['say'][0].upper()+p['say'][1:]+'.',items=its,conditions=have(its)))
            elif ty=='items':
                its=[]
                for iid,nme,q,_ in v:
                    if any(z['id']==iid for z in its): continue
                    d={'id':iid,'name':nme}
                    if q>1: d['qty']=q
                    its.append(d)
                soft_i+=[z for z in its if not any(y['id']==z['id'] for y in soft_i)]
                c=dict(items=its)
                if p['bank']: c['bank']='WITHDRAW'
                if not p['bank'] and p['verb'] in('grab','take','pick up','collect','get'): soft_t+=[{'type':'GROUND_ITEM','name':z['name'],'id':z['id']} for z in its[:8] if z['id']!=995]
                if p['full'] :
                    lbl={'withdraw':'Withdraw','bring':'Bring','grab':'Grab','take':'Take','buy':'Buy','collect':'Collect','pick up':'Pick up','get':'Get'}[p['verb']]
                    near=[e for e in ev if e[1]=='npc' and e[2]=='at' and 0<e[0]-a<160]
                    if near and not p['bank']:
                        nid,pt,s=place(near[0][3],[],hint(t,near[0][0])); dn=spawns[near[0][3]][0][4] if near[0][3] in spawns else None
                        if dn: c['targets']=[dict({'type':'NPC','name':dn},**({'id':nid} if nid else {}))]
                        if pt: c['area']=area(pt)
                    h_=hint(t,a)
                    # things picked up off the ground: outline them wherever they are in view
                    if not p['bank'] and p['verb'] in('grab','take','pick up','collect','get') and 'targets' not in c:
                        c['targets']=[{'type':'GROUND_ITEM','name':z['name'],'id':z['id']} for z in its[:8] if z['id']!=995]
                        if not c['targets']: c.pop('targets')
                    if 'area' not in c and h_ and not p['bank']: c['area']=area(h_,15)
                    add(dict(text=lbl+' '+', '.join((f"{z['qty']} x " if z.get('qty',1)>1 else '')+z['name'] for z in its)+(' from the bank.' if p['bank'] else '.'),**c,conditions=[{'type':'HAS_ITEMS'}] if p['bank'] else have(its)))
        # coverage: every clause must hold a checkable event
        cl=[(z.start(),z.end()) for z in re.finditer(r"[^,;]+",re.sub(r"\([^)]*\)",lambda z:' '*len(z.group()),t))]
        spans=[]
        for a,ty,p,v in ev:
            if ty=='quest' and (v not in SAFE or p=='progress' and v not in G): continue
            if ty=='again' or (ty=='npc' and p!='talk') or (ty=='items' and not p['full']): continue
            spans.append((a,ty))
        def covered():
            if not stages or opt: return False
            if [1 for a_,b_,q_ in qs if not any(e[1]=='quest' and e[0]==a_ for e in ev) and not re.search(r'\b(?:for|to progress) (?:the )?$',t[:a_])]: return False
            if any(e[1]=='again' or (e[1]=='quest' and e[2]=='progress' and e[3] not in G) and not any(z[1]=='npc' and z[2]=='talk' for z in ev) or (e[1]=='items' and not e[2]['full']) for e in ev): return False
            u=re.split(r",|;|\bthen\b|\band (?=(?:"+'|'.join(sorted(ACT-{'x','ring','home','house','fishing','games'}))+r")\b)",re.sub(r"\([^)]*\)",lambda z:' '*len(z.group()),t))
            pos=0
            itemspan=[(e[0],e[0]+10**3) for e in ev if e[1]=='items']
            for part in u:
                st_=t.find(part.strip()[:25],pos) if part.strip() else -1
                if not part.strip(' .'): continue
                w0=re.match(r"\W*(?:and |then |also )?(\w+)",part).group(1).lower() if re.match(r"\W*(?:and |then |also )?(\w+)",part) else ''
                a=st_; b=st_+len(part); pos=max(pos,st_)
                hit=any(a-6<=p0<=b for p0,_ in spans) or bool(re.fullmatch(r"\W*(?:start|continue|resume)\W*",part,re.I))
                # list continuation of an item list ("..., a knife, 24 logs")
                if not hit and side(part) and len(u)>1: hit=True
                if not hit and w0 not in ACT and any(e[1]=='items' and e[2]['full'] and e[0]<a for e in ev): hit=all(item_of(z,k) for z in re.split(r'\band\b|\+',re.sub(r'\b(?:from|at|in|for|along)\b.*$','',part)) if z.strip(' .'))
                if not hit and w0 in('run','go','head','walk','teleport','travel','return','fairy','minigame','home','chronicle','house') and part is not u[-1]: hit=True
                if not hit and part is not u[-1] and re.match(r"\W*(?:and |then |also )*(?:(?:climb|enter|exit|leave the|cross|board)\b|use (?:the|your|a|an) [\w' ]*(?:teleport|portal|fairy ring|spirit tree|quetzal|boat)\b|(?:chop|cut)\W*$|take (?:the|a) (?:quetzal|spirit tree|fairy ring|ship|boat|gnome glider|glider|minecart|mine cart|carpet)\b|charter\b|then (?:take the ship|charter)\b|[\w' ]{3,30}? (?:teleport|necklace|dueling|passage) (?:out )?(?:to|teleport to)\b|[\w' ]{3,30} teleport\W*$)",part,re.I): hit=True
                # "Bank your items, grab X, Y": opening the bank is part of taking the list out of it
                if not hit and re.match(r"\W*(?:then )?(?:re)?bank(?: (?:all )?(?:your|the|everything)\b[\w ]*)?\W*$",part,re.I) and any(e[1]=='items' and e[2]['bank'] for e in ev): hit=True
                if not hit:
                    if '-c' in sys.argv: print('UNCOVERED',k,'|',part.strip()[:120])
                    return False
            return True
        # drop "bring/grab" stages that would hold things up after a quest finishes
        ok=covered()
        if not ok:
            c=dict(text=full)
            tl=[];[tl.append(z) for z in soft_t if z not in tl]
            if tl: c['targets']=tl
            if soft_a: c['area']=soft_a
            elif not tl:
                pm=PP.search(re.split(r'\b(?:until|up to|step where|have to|need to|point where)\b',t)[0])
                if pm: c['area']=area(PL[pm.group(1).lower()],10)
            if soft_i: c['items']=soft_i
            ie=[e[2]['bank'] for e in ev if e[1]=='items']
            if ie and all(ie) and all(e[2]['verb']!='make' for e in ev if e[1]=='items'): c['bank']='WITHDRAW'
            add(c)
        for c in stages:
            c['verified']=False; c['generated']=True; out.append(c)
        stats['auto' if ok else 'manual']+=1; stats['stages']+=len(stages)
        if len(stages)>1 or stages and 'targets' in stages[0] or 'area' in stages[0]: stats['pointed']+=1
for c in hand:
    tg=[z for z in c.get('targets',[]) if z['type']=='NPC']
    if len(tg)==1 and tg[0]['name'] not in('Man','Hans') and 'area' not in c:
        qq=[z['quest'] for z in c.get('conditions',[]) if z.get('quest')]
        i_,pt,_s=place(norm(tg[0]['name']),qq,PL['draynor village'] if 'Draynor' in c['text'] else PL['lumbridge'])
        if pt: c['area']=area(list(pt)); print('hand',tg[0]['name'],i_,pt)
        if i_: tg[0].setdefault('id',i_)
        if _s and dlg(_s) and 'dialogOptions' not in c: c['dialogOptions']=dlg(_s)
# ---- a stop point that is too low would tick a sentence early, so keep only the trustworthy ones
prog=defaultdict(list)
# reviewed by hand: these values come one step before the point the guide means
TOO_EARLY={('ANIMAL_MAGNETISM',100),('ETHICALLY_ACQUIRED_ANTIQUITIES',18),('GHOSTS_AHOY',5),('ENTER_THE_ABYSS',3)}
for c in out:
    for z in c.get('conditions',[]):
        if z['type']=='QUEST_PROGRESS': prog[z['quest']].append((c,z['level']))
dropped=0
for q,L in prog.items():
    first=next((x['at'] for x in G[q]['stages'] if x['at']>0),0); cnt=Counter(v for _,v in L); hi=0
    for c,v in L:
        until=' until ' in c['text'] or ' up to ' in c['text'] or ' to the ' in c['text']
        # value right after starting; repeated value (stage done in any order); lower than an earlier stop
        if (q,v) in TOO_EARLY or v<=first or (cnt[v]>1 and not until) or v<hi or (v==hi and not until):
            c.pop('conditions'); dropped+=1
        else: hi=v
print('stop points kept',sum(1 for L in prog.values() for c,_ in L if c.get('conditions')),'dropped',dropped)
# hand.json may also mark a line as advice only, and a hand cue wins over a line taken for advice
_line=lambda st,m: next((norm_line(x['t']) for x in sent[st] if norm_line(m) in norm_line(x['t'])),None)
norm_line=lambda z:' '.join(z.split()).lower()
advice={(n['step'],_line(n['step'],n['match'])) for n in HAND_NOTES}
assert all(l for _,l in advice),[n for n in HAND_NOTES if not _line(n['step'],n['match'])]
out=[c for c in out if (c['step'],_line(c['step'],c['match'])) not in advice]
byhand={(c['step'],_line(c['step'],c['match'])) for c in hand}
notes=[n for n in notes if (n['step'],_line(n['step'],n['match'])) not in byhand|advice]+HAND_NOTES
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); from shops import add_shops
print('shopkeepers added',add_shops(out,sent,json.load(open(W+'npcspawns.json'))))
cues=sorted(hand+out,key=lambda c:([int(z) for z in c['step'].split('.')]))
json.dump({'cues':cues,'notes':notes},open(W+'cues_out.json','w'),ensure_ascii=False,indent=1)
print(dict(stats),len(cues)); print('nomatch',missing[:10])
print('steps with cues',len({c['step'] for c in cues}),'missing',[k for k in sent if k not in {c['step'] for c in cues}])

if '-v' in sys.argv:
    for p in picked: print(p)

if '-s' in sys.argv:
    print('kept:'); [print(c['step'],c['guide'],c['conditions'][0]['level'],'|',c['text'][:120],'|| next:',next((x['steps'][-1].get('text','')[:80] for x in G[c['guide']]['stages'] if x['at']==c['conditions'][0]['level'] and x['steps']),'?')) for L in prog.values() for c,_ in L if c.get('conditions')]
    print('stops',len(stops),'found',sum(1 for z in stops if z[2])); [print(z) for z in stops]

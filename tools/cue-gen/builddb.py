import re,json,os,glob
from collections import defaultdict
W=os.environ.get('CUEGEN_WORK','work')+'/'; QH=os.environ['QUEST_HELPER']+'/src/main/java/com/questhelper/'
def ids(f):
    # stop before the nested Cert/Placeholder classes: they reuse the same names for noted/placeholder ids
    t=re.split(r'\n\s+public static final class (?:Cert|Placeholder)\b',open(W+f,encoding='utf-8').read())[0]; out={}
    for m in re.finditer(r'/\*\*\n\s*\* (.*?)\n\s*\*/\s*\n\s*public static final int (\w+) = (\d+);|public static final int (\w+) = (\d+);',t):
        if m.group(2): out[m.group(2)]=(int(m.group(3)),m.group(1).strip())
        else: out[m.group(4)]=(int(m.group(5)),None)
    return out
NPC,ITEM,OBJ=ids('NpcID.java'),ids('ItemID.java'),{**ids('ObjectID.java'),**ids('ObjectID1.java')}   # RuneLite splits objects over two files
BYID={i:n for i,n in NPC.values()}
def args(t,i):
    # i at char after '('
    d=1;q=False;cur='';out=[]
    while i<len(t):
        c=t[i]
        if q:
            cur+=c
            if c=='\\': cur+=t[i+1]; i+=1
            elif c=='"': q=False
        elif c=='"': q=True;cur+=c
        elif c in '([{': d+=1;cur+=c
        elif c in ')]}':
            d-=1
            if d==0: out.append(cur.strip()); return out,i
            cur+=c
        elif c==',' and d==1: out.append(cur.strip());cur=''
        else: cur+=c
        i+=1
    return out,i
if __name__!="__main__": raise_stop=True
qhq=open(QH+'questinfo/QuestHelperQuest.java').read()
cls2q=defaultdict(list)
for m in re.finditer(r'^\s*(\w+)\(\s*new (\w+)\(\),\s*Quest\.(\w+)',qhq,re.M): cls2q[m.group(2)].append(m.group(3))
quests={}; steps=[]
for f in glob.glob(QH+'helpers/**/*.java',recursive=True):
    t=re.sub(r'/\*.*?\*/','',open(f,encoding='utf-8').read(),flags=re.S)
    t=re.sub(r'(?m)^\s*//.*$','',t)
    c=os.path.basename(f)[:-5]; v={}
    for m in re.finditer(r'(?:(\w+)\s*=\s*)?new (NpcStep|ObjectStep|ItemStep|DetailedQuestStep|ConditionalStep|DigStep|TileStep|NpcEmoteStep|EmoteStep)\(',t):
        a,_=args(t,m.end()); s={'cls':c,'q':cls2q.get(c,[None])[0],'var':m.group(1),'kind':m.group(2),'dlg':[],'file':f[len(QH):]}
        if m.group(2)=='ConditionalStep': s['default']=a[1] if len(a)>1 else None
        idl=[]
        for x in a[1:3]:
            for y in re.findall(r'\b(NpcID|ObjectID|ItemID)\.(\w+)',x):
                T={'NpcID':NPC,'ObjectID':OBJ,'ItemID':ITEM}[y[0]]
                if y[1] in T: idl.append((y[0],)+T[y[1]])
            if idl: break
        if not idl and m.group(2)=='NpcStep' and len(a)>1 and re.fullmatch(r'\d{2,6}',a[1]):
            idl=[('NpcID',int(a[1]),BYID.get(int(a[1])))]
        s['ids']=idl
        for x in a:
            w=re.match(r'new WorldPoint\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)$',x)
            if w and 'pt' not in s: s['pt']=[int(k) for k in w.groups()]
            if x.startswith('"') and 'text' not in s: s['text']=''.join(re.findall(r'"((?:[^"\\]|\\.)*)"',x))
        steps.append(s)
        if m.group(1) and (m.group(1) not in v or not v[m.group(1)].get('pt')): v[m.group(1)]=s
    for m in re.finditer(r'(\w+)\.(addDialogSteps?|addDialogStepWithExclusions?)\(',t):
        a,_=args(t,m.end())
        if m.group(1) in v:
            for x in a:
                if re.match(r'^"(?:[^"\\]|\\.)*"$',x): v[m.group(1)]['dlg'].append(x[1:-1])
                if 'Exclusion' in m.group(2): break
    # start
    st=re.search(r'\.put\(\s*0\s*,\s*(\w+)\s*\)',t)
    if cls2q.get(c):
        x=st.group(1) if st else None; seen=set(); r=None
        while x and x in v and x not in seen:
            seen.add(x); r=v[x]
            if r['kind']!='ConditionalStep': break
            x=r.get('default')
        for q in cls2q[c]: quests[q]={'start':r,'var':st.group(1) if st else None,'file':f[len(QH):]}
json.dump({'quests':quests,'steps':steps},open(W+'qh.json','w'))
json.dump({'npc':NPC,'item':ITEM,'obj':OBJ},open(W+'ids.json','w'))
print(len(steps),len(quests),sum(1 for q in quests.values() if q['start'] and q['start'].get('pt')))
print([k for k,q in quests.items() if not(q['start'] and q['start'].get('pt'))])
for k in ['MUDFOOTS_BIG_ADVENTURE','THE_BIRDS_AND_THE_WASPS','RUNE_MYSTERIES','X_MARKS_THE_SPOT','DADDYS_HOME']: print(k,quests.get(k))
print([s['text'] for s in steps if s['cls']=='MudfootsBigAdventure' and 'text' in s])
en=re.findall(r'^\t([A-Z_0-9]+)\((\d+), "(.*?)"\)',open(W+'Quest.java').read(),re.M); print(len(en))
json.dump({a:c for a,b,c in en},open(W+'quests_enum.json','w'))
print('not in QH:',[a for a,b,c in en if a not in quests])

"""Helpers for writing prompts by hand. See p1_2.py for how a section reads."""
import json,re,atexit,sys
S=json.load(open('sentences.json')); G=json.load(open('quest_guides.json')); IT={v[0]:v[1] for v in json.load(open('ids.json'))['item'].values()}
vb=lambda n:int(re.search(r'int '+n+r' = (\w+);',open('VarbitID.java').read()).group(1),0)
h=json.load(open('hand.json')); C=h['cues']; notes=h.setdefault('notes',[])
def section(prefix,a,b):
    """Start a section afresh: drops the hand-written prompts and notes it had."""
    z={f'{prefix}.{n}' for n in range(a,b+1)}; C[:]=[c for c in C if c['step'] not in z]; notes[:]=[n for n in notes if n['step'] not in z]
cur=[None,None]
def at(step,i):
    x=[x for x in S[step] if x['i']==i][0]['t']; w=x.split(); n=4
    nz=lambda s:' '.join(s.split()).lower()
    while sum(nz(' '.join(w[:n])) in nz(y['t']) for y in S[step])>1: n+=1
    cur[:]=[step,' '.join(w[:n])]
def note(step,*ids):
    for i in ids: at(step,i); notes.append(dict(step=step,match=cur[1]))
A=lambda x,y,r=5,p=0:dict(x=x,y=y,plane=p,radius=r)
def npc(n,i=None): return dict(type='NPC',name=n,**({'id':i} if i else {}))
def obj(n,i=None,x=None,y=None,p=0): return dict(type='OBJECT',name=n,**({'id':i} if i else {}),**({'at':dict(x=x,y=y,plane=p,radius=3)} if x else {}))
def gi(i,n=None): return dict(type='GROUND_ITEM',name=n or IT[i],id=i)
def its(*L): return [dict(id=a if isinstance(a,int) else a[0],name=IT[a if isinstance(a,int) else a[0]],**({} if isinstance(a,int) else {'qty':a[1]})) for a in L]
HAS=dict(type='HAS_ITEMS'); OWN=dict(type='OWNS_ITEMS'); BANK=dict(type='BANK_OPENED'); LACK=dict(type='LACKS_ITEMS'); HERE=dict(type='AT_AREA')
def AT(*a,**k): return dict(type='AT_AREA',area=A(*a,**k))
TALK=lambda n:dict(type='TALKED_TO',npc=n)
BIT=lambda v,b:dict(type='VARP_BIT',varp=v,bit=b)
def P(q,n):
    assert any(s['at']>=n for s in G[q]['stages']),(q,n); return dict(type='QUEST_PROGRESS',quest=q,level=n)
ST=lambda q:dict(type='QUEST_STARTED',quest=q); DONE=lambda q:dict(type='QUEST_COMPLETE',quest=q)
def c(text,*cond,**k):
    d=dict(step=cur[0],match=cur[1],text=text,**k)
    if cond: d['conditions']=list(cond)
    d['verified']=False; C.append(d)
def way(text,cond,**k): c(text,cond,onTheWay=True,**k)
def quest(text,q,cond,**k): c(text,cond,guide=q,**k)
BANKS=dict(ardy=A(2655,3283,6),draynor=A(3092,3244,6),veast=A(3253,3420,6),fala=A(3012,3355,6),khaz=A(2661,3162,8))
ARD,VAR,KOU=1196,1176,2085


_D={(d['diary'],d['task']):d['flag'] for d in json.load(open('diaries.json'))}
DIARY=lambda d,t:dict(_D[d,t])
SKILL=lambda s,n:dict(type='SKILL_LEVEL',skill=s,level=n)
SKILLXP=lambda s,n:dict(type='SKILL_XP',skill=s,level=n)
VARBIT=lambda i,n:dict(type='VARBIT',varbit=i,level=n)
def save():
    json.dump(h,open('hand.json','w'),ensure_ascii=False,indent=1); print(len(C),'prompts',len(notes),'notes')

import json,re
d=json.load(open('/home/claude/cuework/cues_out.json')); S=json.load(open('/home/claude/cuework/sentences.json')); O=json.load(open('/home/claude/runelite-bruhsailor/src/main/resources/cues.json'))
nz=lambda s:re.sub(r'\s+',' ',s).lower()
def ix(L):
    b={}
    for c in L: b.setdefault(c['step'],[]).append(nz(c['match']))
    return lambda k,t:any(m in nz(t) for m in b.get(k,[]))
c,n,o=ix(d['cues']),ix(d['notes']),ix(O['cues'])
B=[(k,x['i'],x['t']) for k,ss in S.items() for x in ss if x['i']>=0]
print('boxed',len(B),'cued',sum(c(k,t) for k,i,t in B),'neither',sum(not c(k,t) and not n(k,t) for k,i,t in B))
lost=[z for z in B if o(z[0],z[2]) and not c(z[0],z[2])]; new=[z for z in B if c(z[0],z[2]) and not o(z[0],z[2])]
print('== lost',len(lost)); [print(z[0],z[1],z[2][:110]) for z in lost]
print('== new',len(new)); [print(z[0],z[1],z[2][:90]) for z in new[::3]]
v=re.compile(r"\b(grab|buy|run to|teleport|talk to|speak|go to|bank|head|collect|complete|start|visit|pick up|return|take)\b",re.I)
q=[z for z in B if not c(z[0],z[2]) and v.search(z[2])]; print('== notes with action word',len(q)); [print(z[0],z[1],z[2][:120]) for z in q]

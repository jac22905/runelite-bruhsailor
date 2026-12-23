"""Shopkeepers for "buy ..." lines that name a shop, or nobody at all. The generator cannot tell who runs a
shop from its name, so without this such a line points at the middle of the town.
(step, words in the line) -> (shopkeeper, spawn to use when several share the name)"""
SHOPS={
 ('1.1.9','lovecraft'):('Ezekial Lovecraft',None),
 ('1.1.11','raw chicken, three raw beef'):('Wydin',None),
 ('1.1.11','woad leaves'):('Wyson the gardener',None),
 ('1.1.13','buy 100 mind'):('Aubury',None),
 ('1.1.15','steel nails'):('Sawmill operator',(3302,3492)),
 ('1.1.17','shears'):('Jennifer',None),
 ('1.2.1','chronicle cards'):('Diango',None),
 ('1.2.2','run to betty'):('Betty',None),
 ('1.2.9','mage arena'):('Lundail',None),
 ('1.2.14','asgarnian ale'):('Tostig',None),
 ('1.2.14','lockpicks'):('Martin Thwait',None),
 ('1.3.1','nature runes'):('Lundail',None),
 ('1.3.5','candle maker'):('Candle maker',None),
 ('1.3.10','rune pickaxe'):('Tati',None),
 ('1.3.21','razmire'):('Razmire Keelgan',(3489,3296)),
 ('1.3.30','steel nails'):('Sawmill operator',(3302,3492)),
 ('1.4.1','climbing boots'):('Tenzing',None),
 ('1.4.17','elnock'):('Elnock Inquisitor',None),
 ('1.4.31','rune thrownaxes'):('Tribal Weapon Salesman',None),
 ('2.1.1','nature runes'):('Wizard Akutha',None),
 ('2.1.2','soul runes'):('Wizard Akutha',None),
 ('2.1.8','gold leaf'):('Stonemason',None),
 ('2.1.8','silk at the clothes'):('Vermundi',None),
 ('2.1.10','ammo mould'):('Nulodion',None),
 ('2.1.26','18 planks from razmire'):('Razmire Keelgan',(3489,3296)),
 ('2.1.26','11 more planks from razmire'):('Razmire Keelgan',(3489,3296)),
 ('2.1.30','grand tree groceries'):('Hudo',None),
 ('2.1.31','limestone'):('Razmire Keelgan',(3489,3296)),
 ('2.1.33','nature runes'):('Wizard Akutha',None),
 ('2.2.5','chainmail shop'):('Wayne',None),
 ('3.1.5','dragon mace'):('Helemos',None),
 ('3.2.7','magic stones'):('Stonemason',None),
}
def add_shops(cues,sentences,spawns):
    """Point every "Buy ..." stage without an NPC of its own at the shopkeeper. Returns how many were changed."""
    norm=lambda s:' '.join(s.split()).lower(); done=0; used=set()
    for c in cues:
        if not c['text'].startswith('Buy') or any(t['type']=='NPC' for t in c.get('targets') or []): continue
        line=next((norm(x['t']) for x in sentences[c['step']] if norm(c['match']) in norm(x['t'])),'')
        for (step,words),(name,at) in SHOPS.items():
            if c['step']!=step or words not in line: continue
            if c['step']=='1.1.17' and 'Shears' not in c['text']: continue   # the chef's hat is sold next door
            s=[n for n in spawns if n['name']==name and (at is None or (abs(n['x']-at[0])<9 and abs(n['y']-at[1])<9))]
            t={'type':'NPC','name':name}
            if s:
                t['id']=s[0]['id']; x,y,p=s[0]['x'],s[0]['y'],s[0]['p']
            else: (x,y),p=at,0
            c['targets']=(c.get('targets') or [])+[t]; c['area']={'x':x,'y':y,'plane':p,'radius':5}; used.add((step,words)); done+=1
    unused=set(SHOPS)-used
    if unused: print('shops not used',sorted(unused))
    return done

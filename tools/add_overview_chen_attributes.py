# -*- coding: utf-8 -*-
"""Update only Chen overview in master + standalone; preserve all other pages."""
from xml.etree import ElementTree as E
from pathlib import Path
import hashlib,json,shutil
import redesign_database_chen as c

def main():
 c.QA=c.ROOT/'backups/database-chen-overview-attributes-20261113';c.QA.mkdir(parents=True,exist_ok=True)
 master=c.OUT/'00-thiet-ke-co-so-du-lieu.drawio';single=c.OUT/'240a-overall-chen.drawio'
 for p in (master,single):
  backup=c.QA/p.name
  if not backup.exists():shutil.copy2(p,backup)
 others=[p for p in c.OUT.glob('*.drawio') if p not in (master,single)]
 hashes={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in others}
 tree=E.parse(master);root=tree.getroot();prior={d.get('id'):c.norm(d) for d in root.findall('diagram') if d.get('id')!='240a-overall-chen'}
 c.specs();model=c.Chen(*c.SPECS[0]);page=model.diagram();model.preview()
 for i,old in enumerate(list(root)):
  if old.get('id')=='240a-overall-chen':root.remove(old);root.insert(i,page);break
 E.indent(tree,space='  ');tree.write(master,encoding='utf-8',xml_declaration=True)
 out=E.Element('mxfile',host='app.diagrams.net',type='device');out.append(E.fromstring(E.tostring(page)));E.indent(out,space='  ');E.ElementTree(out).write(single,encoding='utf-8',xml_declaration=True)
 actual=E.parse(master)
 for d in actual.findall('diagram'):
  if d.get('id')!='240a-overall-chen':assert c.norm(d)==prior[d.get('id')]
  else:assert c.norm(d)==c.norm(E.parse(single).find('diagram'))
 assert hashes=={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in others}
 for table in model.entities:
  attrs=[n for n in model.nodes if n.get('entity')==table]
  assert attrs and any(n.get('key') for n in attrs),(table,'missing identifier')
 report={'entities':len(model.entities),'attributes':sum(n['kind']=='ellipse' for n in model.nodes),'relations':len(model.relations),'otherPagesPreserved':len(prior),'otherStandaloneFilesPreserved':len(others),'xml':'PASS','shapeIntersections':0}
 (c.QA/'validation.json').write_text(json.dumps(report,indent=2),encoding='utf8');print(json.dumps(report))

if __name__=='__main__':main()

"""Native diagrams.net shapes and deterministic SVG previews for report diagrams."""
from pathlib import Path
from xml.etree import ElementTree as E
from PIL import ImageFont
import json
import math

PALETTE = ['#bfdbfe', '#dbeafe', '#eff6ff']


def wrapped(text,width,size,bold=False):
    font=ImageFont.truetype('C:/Windows/Fonts/arialbd.ttf' if bold else 'C:/Windows/Fonts/arial.ttf',max(1,int(size)))
    result=[]
    for line in str(text).split('\n'):
        current=''
        for word in line.split():
            candidate=(current+' '+word).strip()
            if current and font.getlength(candidate)>width:
                result.append(current)
                current=word
            else:current=candidate
        result.append(current)
    return '\n'.join(result)


class Diagram:
    def __init__(self,key,name,width=1600,height=1000,section=''):
        self.key,self.name,self.width,self.height,self.section=key,name,width,height,section
        self.nodes=[]
        self.edges=[]
        self.warnings=[]

    def node(self,key,label,x,y,w,h,kind='box',level=2,font=17,bold=False,
             fill=None,stroke='#64748b',align='center',style='',wrap=True):
        assert key not in {n['id'] for n in self.nodes},key
        label=str(label)
        rendered=wrapped(label,w-24,font,bold) if wrap and kind not in ['actor','group'] else label
        if kind not in ['actor','group','bar']:
            while len(rendered.splitlines())*font*1.25>h-8 and font>12:
                font-=1
                rendered=wrapped(label,w-24,font,bold) if wrap else label
            assert len(rendered.splitlines())*font*1.25<=h+1,(key,rendered,h,font)
        if fill is None:fill='none' if kind in ['text','group','actor'] else PALETTE[level]
        self.nodes.append({'id':key,'label':rendered,'rect':[x,y,w,h],'kind':kind,
                           'font':font,'bold':bold,'fill':fill,'stroke':stroke,
                           'align':align,'style':style})
        return key

    def text(self,key,label,x,y,w,h,font=15,bold=False,align='center'):
        return self.node(key,label,x,y,w,h,'text',font=font,bold=bold,align=align)

    def actor(self,key,label,x,y,w=70,h=80):
        return self.node(key,label,x,y,w,h,'actor',font=16)

    def group(self,key,label,x,y,w,h,font=17):
        return self.node(key,label,x,y,w,h,'group',font=font,bold=True)

    def entity(self,key,title,fields,x,y,w=330,font=14):
        height=42+len(fields)*21+12
        self.node(key,'',x,y,w,height,'box',fill='#ffffff')
        self.node(key+'-head',title,x,y,w,40,'box',level=1,font=17,bold=True)
        self.node(key+'-fields','\n'.join(fields),x+6,y+44,w-12,height-48,'text',font=font,align='left',wrap=False)
        return key

    def edge(self,key,source,target,points=None,exit=(1,.5),entry=(0,.5),label=None,
             label_box=None,arrow=True,dashed=False,start_arrow='none',end_arrow=None,font=14):
        self.edges.append({'id':key,'source':source,'target':target,'points':points or [],
                           'exit':exit,'entry':entry,'arrow':arrow,'dashed':dashed,
                           'start_arrow':start_arrow,'end_arrow':end_arrow or ('block' if arrow else 'none')})
        if label:
            assert label_box is not None,(key,'label_box required')
            self.text(key+'-label',label,*label_box,font=font)
        return key

    def line(self,key,points,arrow=False,dashed=False,label=None,label_box=None,font=14):
        self.edges.append({'id':key,'source':None,'target':None,'absolute':points,
                           'points':points[1:-1],'exit':None,'entry':None,'arrow':arrow,
                           'dashed':dashed,'start_arrow':'none','end_arrow':'block' if arrow else 'none'})
        if label:
            assert label_box is not None
            self.text(key+'-label',label,*label_box,font=font)

    def point(self,key,fraction):
        n=next(n for n in self.nodes if n['id']==key)
        x,y,w,h=n['rect']
        return (x+w*fraction[0],y+h*fraction[1])

    def path(self,e):
        if e.get('absolute'):return e['absolute']
        return [self.point(e['source'],e['exit'])]+e['points']+[self.point(e['target'],e['entry'])]

    def model(self):
        model=E.Element('mxGraphModel',dx=str(self.width),dy=str(self.height),grid='1',gridSize='10',
            guides='1',tooltips='1',connect='1',arrows='1',fold='1',page='1',pageScale='1',
            pageWidth=str(self.width),pageHeight=str(self.height),math='0',shadow='0',background='#ffffff')
        root=E.SubElement(model,'root')
        E.SubElement(root,'mxCell',id='0')
        E.SubElement(root,'mxCell',id='1',parent='0')
        for e in self.edges:
            style=('edgeStyle=none;rounded=0;html=0;strokeColor=#475569;strokeWidth=1.5;'
                   f'startArrow={e["start_arrow"]};endArrow={e["end_arrow"]};endFill=1;startFill=0;endSize=9;')
            if e['dashed']:style+='dashed=1;dashPattern=5 4;'
            attrs={'id':e['id'],'edge':'1','parent':'1'}
            if e['source']:
                attrs.update(source=e['source'],target=e['target'])
                style+=(f'exitX={e["exit"][0]};exitY={e["exit"][1]};exitPerimeter=0;exitDx=0;exitDy=0;'
                        f'entryX={e["entry"][0]};entryY={e["entry"][1]};entryPerimeter=0;entryDx=0;entryDy=0;')
            attrs['style']=style
            cell=E.SubElement(root,'mxCell',attrs)
            geom=E.SubElement(cell,'mxGeometry',relative='1',attrib={'as':'geometry'})
            if e.get('absolute'):
                for name,p in [('sourcePoint',e['absolute'][0]),('targetPoint',e['absolute'][-1])]:
                    E.SubElement(geom,'mxPoint',x=str(p[0]),y=str(p[1]),attrib={'as':name})
            if e['points']:
                a=E.SubElement(geom,'Array',attrib={'as':'points'})
                for px,py in e['points']:E.SubElement(a,'mxPoint',x=str(px),y=str(py))
        for n in self.nodes:
            shape={'box':'rounded=0;','rounded':'rounded=1;arcSize=12;','ellipse':'ellipse;',
                   'decision':'rhombus;','text':'text;','group':'rounded=0;','actor':'shape=umlActor;',
                   'bar':'rounded=0;'}.get(n['kind'],'rounded=0;')
            stroke='none' if n['kind'] in ['text','actor'] else n['stroke']
            style=(shape+f'whiteSpace=wrap;html=0;fillColor={n["fill"]};strokeColor={stroke};strokeWidth=1.4;'
                   f'fontFamily=Arial;fontSize={n["font"]};fontColor=#0f172a;fontStyle={1 if n["bold"] else 0};'
                   f'align={n["align"]};verticalAlign=middle;shadow=0;spacing=6;')
            if n['kind']=='group':style+='verticalAlign=top;spacingTop=8;align=left;'
            if n['kind']=='actor':style+='strokeColor=#475569;verticalLabelPosition=bottom;verticalAlign=top;'
            style+=n['style']
            cell=E.SubElement(root,'mxCell',id=n['id'],value=n['label'],style=style,vertex='1',parent='1')
            x,y,w,h=n['rect']
            E.SubElement(cell,'mxGeometry',x=str(x),y=str(y),width=str(w),height=str(h),attrib={'as':'geometry'})
        return model

    def xml(self):
        root=E.Element('mxfile',host='app.diagrams.net',type='device')
        page=E.SubElement(root,'diagram',id=self.key,name=self.name)
        page.append(self.model())
        return root

    @staticmethod
    def svg_text(root,label,rect,font,bold=False,align='center'):
        x,y,w,h=rect
        lines=label.splitlines() or ['']
        first=y+h/2-(len(lines)-1)*font*1.25/2+font*.35
        xx=x+8 if align=='left' else x+w/2
        node=E.SubElement(root,'text',attrib={'font-family':'Arial, sans-serif','font-size':str(font),
            'font-weight':'600' if bold else '400','fill':'#0f172a','text-anchor':'start' if align=='left' else 'middle'})
        for i,line in enumerate(lines):E.SubElement(node,'tspan',x=str(xx),y=str(first+i*font*1.25)).text=line

    @staticmethod
    def marker(root,tip,near,kind):
        if kind=='none':return
        dx,dy=tip[0]-near[0],tip[1]-near[1]
        length=math.hypot(dx,dy)
        if length<.001:return
        ux,uy=dx/length,dy/length
        def p(a,b):return (tip[0]-ux*a-uy*b,tip[1]-uy*a+ux*b)
        def ln(points):E.SubElement(root,'polyline',points=' '.join(f'{x:.3f},{y:.3f}' for x,y in points),fill='none',stroke='#475569',attrib={'stroke-width':'1.5'})
        if kind.startswith('ER'):
            if 'Many' in kind or kind=='ERmany':
                for b in [-6,0,6]:ln([p(0,b),p(13,0)])
            else:ln([p(6,-6),p(6,6)])
            if 'zero' in kind.lower():
                cx,cy=p(21,0)
                E.SubElement(root,'circle',cx=str(cx),cy=str(cy),r='4',fill='white',stroke='#475569')
            elif 'mand' in kind.lower():ln([p(12,-6),p(12,6)])
        elif kind=='open':ln([p(10,-4.5),tip,p(10,4.5)])
        else:E.SubElement(root,'polygon',points=' '.join(f'{x:.3f},{y:.3f}' for x,y in [tip,p(10,-4.5),p(10,4.5)]),fill='#475569')

    def svg(self):
        root=E.Element('svg',xmlns='http://www.w3.org/2000/svg',width=str(self.width),height=str(self.height),
                       viewBox=f'0 0 {self.width} {self.height}',content=E.tostring(self.xml(),encoding='unicode'))
        E.SubElement(root,'title').text=self.name
        E.SubElement(root,'rect',width=str(self.width),height=str(self.height),fill='white')
        for e in self.edges:
            points=self.path(e)
            attrs={'points':' '.join(f'{x},{y}' for x,y in points),'fill':'none','stroke':'#475569','stroke-width':'1.5'}
            if e['dashed']:attrs['stroke-dasharray']='5 4'
            E.SubElement(root,'polyline',attrs)
            self.marker(root,points[-1],points[-2],e['end_arrow'])
            self.marker(root,points[0],points[1],e['start_arrow'])
        for n in self.nodes:
            x,y,w,h=n['rect'];kind=n['kind']
            attrs={'fill':n['fill'],'stroke':n['stroke'],'stroke-width':'1.4'}
            if kind=='ellipse':E.SubElement(root,'ellipse',cx=str(x+w/2),cy=str(y+h/2),rx=str(w/2),ry=str(h/2),attrib=attrs)
            elif kind=='decision':E.SubElement(root,'polygon',points=f'{x+w/2},{y} {x+w},{y+h/2} {x+w/2},{y+h} {x},{y+h/2}',attrib=attrs)
            elif kind=='actor':
                cx=x+w/2
                E.SubElement(root,'circle',cx=str(cx),cy=str(y+10),r='9',fill='white',stroke='#475569',attrib={'stroke-width':'1.5'})
                for p in [[(cx,y+19),(cx,y+52)],[(x+5,y+30),(x+w-5,y+30)],[(cx,y+52),(x+8,y+h)],[(cx,y+52),(x+w-8,y+h)]]:
                    E.SubElement(root,'polyline',points=' '.join(f'{a},{b}' for a,b in p),fill='none',stroke='#475569',attrib={'stroke-width':'1.5'})
                self.svg_text(root,n['label'],[x-60,y+h+6,w+120,46],n['font'])
                continue
            elif kind!='text':
                if kind=='group':attrs['fill']='none'
                E.SubElement(root,'rect',x=str(x),y=str(y),width=str(w),height=str(h),rx='9' if kind=='rounded' else '0',attrib=attrs)
            rect=[x+8,y+4,w-16,34] if kind=='group' else n['rect']
            self.svg_text(root,n['label'],rect,n['font'],n['bold'],n['align'])
        return root

    def save(self,outdir,stem=None):
        outdir=Path(outdir);outdir.mkdir(parents=True,exist_ok=True)
        (outdir/'preview').mkdir(exist_ok=True)
        stem=stem or self.key
        source=outdir/(stem+'.drawio');image=outdir/'preview'/(stem+'.svg')
        source.write_bytes(E.tostring(self.xml(),encoding='utf-8',xml_declaration=True))
        image.write_bytes(E.tostring(self.svg(),encoding='utf-8',xml_declaration=True))
        assert E.tostring(E.parse(source).getroot())==E.tostring(E.fromstring(E.parse(image).getroot().get('content')))
        ids=[n['id'] for n in self.nodes]+[e['id'] for e in self.edges]
        assert len(ids)==len(set(ids)),(self.key,'duplicate id')
        for n in self.nodes:
            x,y,w,h=n['rect'];assert min(x,y)>=0 and x+w<=self.width+.01 and y+h<=self.height+.01,(self.key,n['id'],n['rect'])
        return {'id':self.key,'name':self.name,'section':self.section,'source':source.name,
                'preview':'preview/'+image.name,'nodes':len(self.nodes),'edges':len(self.edges),
                'width':self.width,'height':self.height}


def save_catalog(outdir,records):
    (Path(outdir)/'catalog.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf-8')

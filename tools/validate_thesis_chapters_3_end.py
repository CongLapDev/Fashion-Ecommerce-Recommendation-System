"""Read-only native Word validation; never save or update the user's front matter."""
from pathlib import Path
import json
import win32com.client

ROOT=Path(__file__).resolve().parents[1]
QA=ROOT/'backups/thesis-chapters-3-end-20261121'
candidate=QA/'report-chapters-3-end-candidate.docx'
app=win32com.client.DispatchEx('Word.Application')
app.Visible=False
app.DisplayAlerts=0
app.AutomationSecurity=3
doc=None
try:
    doc=app.Documents.Open(str(candidate),ReadOnly=True,AddToRecentFiles=False,ConfirmConversions=False)
    doc.Repaginate()
    result={'opened_by_word':True,'read_only':bool(doc.ReadOnly),'pages':doc.ComputeStatistics(2),'paragraphs':doc.Paragraphs.Count,'tables':doc.Tables.Count,'inline_shapes':doc.InlineShapes.Count,'equations':doc.OMaths.Count,'headings':[]}
    pdf=QA/'report-chapters-3-end-preview.pdf'
    doc.ExportAsFixedFormat(str(pdf),17,OpenAfterExport=False,OptimizeFor=0,Range=0,Item=0,IncludeDocProps=False,KeepIRM=False,CreateBookmarks=1,DocStructureTags=True,BitmapMissingFonts=True,UseISO19005_1=False)
    result['pdf']=str(pdf)
    import fitz
    with fitz.open(pdf) as rendered:
        for text in ['CHƯƠNG 3.','3.5.5. Đánh giá','CHƯƠNG 4.','TÀI LIỆU THAM KHẢO','Phụ lục C.']:
            result['headings'].append({'text':text,'pdf_pages':[i+1 for i,p in enumerate(rendered) if text in p.get_text()]})
    (QA/'word-validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))
finally:
    if doc is not None:doc.Close(SaveChanges=0)
    app.Quit(SaveChanges=0)

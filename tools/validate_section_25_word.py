"""Open the candidate in Word and validate equations, fields, and actual page layout."""
from pathlib import Path
import json
import pythoncom
import win32com.client

ROOT=Path(__file__).resolve().parents[1]
QA=ROOT/'backups/thesis-section-25-20261116'
pythoncom.CoInitialize()
word=doc=None
try:
    word=win32com.client.DispatchEx('Word.Application')
    word.Visible=False;word.DisplayAlerts=0;word.AutomationSecurity=3
    print('WORD_STARTED',flush=True)
    doc=word.Documents.Open(str(QA/'report-section-25-candidate.docx'),ConfirmConversions=False,ReadOnly=False,AddToRecentFiles=False,Visible=False)
    print('WORD_OPENED',flush=True)
    doc.ActiveWindow.View.ShowFieldCodes=False
    doc.Fields.Update()
    for toc in doc.TablesOfContents:toc.Update()
    for tof in doc.TablesOfFigures:tof.Update()
    doc.Repaginate()
    for toc in doc.TablesOfContents:toc.UpdatePageNumbers()
    start=doc.Content.Duplicate
    start.Find.ClearFormatting();start.Find.Text='2.5. Thiết kế hệ thống gợi ý sản phẩm'
    hits=[]
    while start.Find.Execute():
        hits.append((start.Start,start.End,start.Information(3)))
        start.Collapse(0)
    # Last exact occurrence is the body heading rather than its TOC entry.
    startpos=hits[-1][0]
    end=doc.Range(startpos,doc.Content.End)
    end.Find.ClearFormatting();end.Find.Text='2.6. Thiết kế giao diện hệ thống';assert end.Find.Execute()
    section=doc.Range(startpos,end.Start)
    result=dict(open='PASS',total_pages=doc.ComputeStatistics(2),section_start_page=doc.Range(startpos,startpos).Information(3),
                section_end_page=doc.Range(end.Start-1,end.Start).Information(3),section_math_objects=section.OMaths.Count,
                section_tables=section.Tables.Count,total_images=doc.InlineShapes.Count,total_math_objects=doc.OMaths.Count,
                comments=doc.Comments.Count,section_equation_pages=[section.OMaths(i).Range.Information(3) for i in range(1,section.OMaths.Count+1)])
    assert section.OMaths.Count>=100,result
    doc.Save()
    print(json.dumps(result),flush=True)
    doc.ExportAsFixedFormat(str(QA/'word-layout-preview.pdf'),17,False)
    (QA/'word-validation.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    print('WORD_PREVIEW_READY',flush=True)
finally:
    if doc is not None:doc.Close(SaveChanges=False)
    if word is not None:word.Quit()
    pythoncom.CoUninitialize()

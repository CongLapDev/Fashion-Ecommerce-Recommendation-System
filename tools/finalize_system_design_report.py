"""Verify the assembled report in Word and export its publication preview."""
from pathlib import Path
import json
import pythoncom
import win32com.client

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT/'deliverables/system-design-20261108'
EVIDENCE = ROOT/'backups/system-design-20261108'
path = ROOT/'deliverables/Bao_cao_dac_ta_thiet_ke_HCL_Fashion_20261108.docx'
manifest = json.loads((EVIDENCE/'manifest.json').read_text(encoding='utf-8'))
pythoncom.CoInitialize()
word = document = None
try:
    word = win32com.client.DispatchEx('Word.Application')
    word.Visible = False
    word.DisplayAlerts = 0
    word.AutomationSecurity = 3
    print('WORD_STARTED', flush=True)
    document = word.Documents.Open(FileName=str(path), ConfirmConversions=False,
                                   ReadOnly=False, AddToRecentFiles=False, Visible=False)
    print('DOCUMENT_OPENED', flush=True)
    document.Fields.Update()
    for toc in document.TablesOfContents:
        toc.Update()
    document.Repaginate()
    for toc in document.TablesOfContents:
        toc.UpdatePageNumbers()
    images = document.InlineShapes.Count
    image_pages = [document.InlineShapes(i).Range.Information(3) for i in range(1,images+1)]
    result = {'wordOpen':'PASS','wordVersion':str(word.Version),
              'pages':document.ComputeStatistics(2),'images':images,
              'toc':document.TablesOfContents.Count,'tables':document.Tables.Count,
              'sections':document.Sections.Count,'imagePages':image_pages}
    assert images == manifest['diagrams']
    assert len(set(image_pages)) == images
    assert result['toc'] == 1
    document.Save()
    print(json.dumps(result), flush=True)
    document.ExportAsFixedFormat(OutputFileName=str(BASE/'Bao_cao_dac_ta_thiet_ke_HCL_Fashion.pdf'),
                                 ExportFormat=17,OpenAfterExport=False)
    (EVIDENCE/'word-validation.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    print('PDF_EXPORTED', flush=True)
finally:
    if document is not None:
        document.Close(SaveChanges=False)
    if word is not None:
        word.Quit()
    pythoncom.CoUninitialize()

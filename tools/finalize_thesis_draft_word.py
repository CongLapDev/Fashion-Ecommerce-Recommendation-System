"""Open, paginate, update the TOC, and verify the generated draft in Word."""
from pathlib import Path
import json
import sys
import pythoncom
import win32com.client

ROOT = Path(__file__).resolve().parents[1]
path = ROOT / 'deliverables/Bao_cao_do_an_HCL_Fashion_Ban_nhap.docx'
manifest_path = ROOT / 'deliverables/report-draft/document-manifest.json'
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
    print('DOC_OPENED', flush=True)
    document.Content.Font.Name = 'Times New Roman'
    document.Content.Font.Size = 13
    for section in document.Sections:
        section.PageSetup.TopMargin = 2.5 * 72 / 2.54
        section.PageSetup.BottomMargin = 2.5 * 72 / 2.54
        section.PageSetup.LeftMargin = 3 * 72 / 2.54
        section.PageSetup.RightMargin = 2 * 72 / 2.54
        for footer in section.Footers:
            footer.Range.Font.Name = 'Times New Roman'
            footer.Range.Font.Size = 13
            footer.Range.ParagraphFormat.Alignment = 2
            footer.Range.Fields.Update()
    document.Fields.Update()
    for toc in document.TablesOfContents:
        toc.Update()
        toc.Range.Font.Name = 'Times New Roman'
        toc.Range.Font.Size = 13
    document.Repaginate()
    for toc in document.TablesOfContents:
        toc.UpdatePageNumbers()
    pages = document.ComputeStatistics(2)
    document.Save()
    manifest = json.loads(manifest_path.read_text(encoding='utf-8'))
    manifest['wordOpen'] = 'PASS'
    manifest['wordVersion'] = str(word.Version)
    manifest['pageCount'] = pages
    manifest['tocCount'] = document.TablesOfContents.Count
    manifest['tableCount'] = document.Tables.Count
    manifest['inlineImageCount'] = document.InlineShapes.Count
    manifest['formatCheck'] = {
        'font': document.Content.Font.Name,
        'sizePt': document.Content.Font.Size,
        'marginsPoints': {
            k: getattr(document.Sections(1).PageSetup, prop)
            for k, prop in [('top','TopMargin'),('bottom','BottomMargin'),
                            ('left','LeftMargin'),('right','RightMargin')]
        },
        'lineSpacingRuleNormal': document.Styles('Normal').ParagraphFormat.LineSpacingRule,
        'lineSpacingNormal': document.Styles('Normal').ParagraphFormat.LineSpacing,
    }
    manifest_path.write_text(json.dumps(manifest, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
    print(json.dumps({k:manifest[k] for k in ['wordOpen','pageCount','tocCount',
                                           'tableCount','inlineImageCount','formatCheck']},
                     ensure_ascii=False), flush=True)
    if '--pdf-preview' in sys.argv:
        pdf = ROOT / 'backups/thesis-word-preview.pdf'
        print('PDF_EXPORT_STARTED', flush=True)
        document.ExportAsFixedFormat(OutputFileName=str(pdf), ExportFormat=17,
                                     OpenAfterExport=False)
        print('PDF_EXPORTED', pdf.stat().st_size, flush=True)
finally:
    if document is not None:
        document.Close(SaveChanges=False)
        print('DOC_CLOSED', flush=True)
    if word is not None:
        word.Quit()
        print('WORD_QUIT', flush=True)
    pythoncom.CoUninitialize()

/* 1.1.2, the reader's additions (the author, 2026-12-11 and 2026-12-12). Proposed here, for approval.
   - Back after a jump (R111-134): a link or a Contents entry that moves the view leaves a notice under
     the page position, in the find bar's look: "Back to page N", its key Alt+←, and ×. A click or
     Alt+← goes back and closes it; a newer jump replaces it (one step, not a history); another file
     drops it. Alt+← with no notice changes file, as before.
   - Contents folding and keys: an entry with entries under it has a chevron that folds them. The panel
     first opens with the top level only, and the branch holding the page in view unfolded. What the
     reader unfolds or folds stays while the file is open; each opening unfolds the branch in view
     again. The list does not unfold as the pages scroll: an entry for the page in view inside a
     folded branch marks its shown parent. ↑ ↓ move, → unfolds or steps in, ← folds or steps out,
     Enter goes to the entry, Home and End, Esc closes. A PDF's own open/closed flags are not read.
     The entry picked is marked while its page is on screen, though the page in view (the first of
     its row, two across) may hold an earlier one; then the page in view's entry again.
   - Selection across pages: a drag carries the selection over a page's edge, scrolling the view at
     the edge as it goes. Copy joins the pages' text with a line break; the menu is R111-129's.
     A triple-click selects the line (a PDF holds no paragraphs), Shift+click selects from the
     selection's start or the last click to there, on any page, and Ctrl+A selects every page.
   - Zoom in a presentation: the viewer's zoom pill in the presentation's bar, between the page and
     Exit, with its menu (Fit, Fill, Actual, the slider and the percentage). Fit is the default and
     shows the whole page. Ctrl + wheel and Ctrl + = / − / 0 zoom too. A page larger than the screen
     moves by dragging or the wheel; a click that does not drag still turns the page. A new page keeps
     the zoom and starts at its top. Leaving the presentation forgets it. */
Object.assign(icons,{chevronDown:'<path d="m6 9 6 6 6-6"/>',chevronRightSmall:'<path d="m9 6 6 6-6 6"/>'});

/* Back after a jump. */
function renderBack(){
  const notice=$('#pdf-back'),on=pdfShown()&&!pdf.locked&&pdf.back!=null&&!pdf.present;
  notice.hidden=!on;
  notice.classList.toggle('under-find',pdf.find!==null);
  if(on)notice.innerHTML=`<button class="pdf-back-go" data-pdf="back">${icon('chevronLeft')}<span>Back to page ${pdf.back}</span><kbd>Alt+←</kbd></button><button class="icon-button" data-pdf="back-close" aria-label="Close">×</button>`;
}
function jumpTo(page){
  pdf.back=pdf.page;scrollToPage(page);renderBack();
}

/* Contents that fold. An entry's children are the entries after it at a deeper level. */
function childrenOf(outline,index){
  const level=outline[index][0],kids=[];
  for(let i=index+1;i<outline.length&&outline[i][0]>level;i++)if(outline[i][0]===level+1)kids.push(i);
  return kids;
}
function shownRows(outline){
  const rows=[];let hiddenBelow=Infinity;
  outline.forEach((entry,index)=>{
    if(entry[0]>hiddenBelow)return;
    hiddenBelow=Infinity;rows.push(index);
    if(childrenOf(outline,index).length&&!pdf.unfolded.has(index))hiddenBelow=entry[0];
  });
  return rows;
}
function defaultUnfolded(outline){
  const current=[...outline.keys()].reverse().find(i=>outline[i][2]<=pdf.page),open=new Set();
  if(current==null)return open;
  for(let i=current,level=outline[current][0];i>=0&&level>0;i--)if(outline[i][0]<level){open.add(i);level=outline[i][0];}
  return open;
}
/* The entry for the page in view, or the shown entry it is folded under. */
function shownCurrent(outline,rows){
  const picked=pdf.picked,onScreen=picked&&picked.page>=pdf.page&&picked.page<pdf.page+(pdf.across||1)+1;
  if(picked&&!onScreen)pdf.picked=null;
  let at=onScreen?picked.index:[...outline.keys()].reverse().find(i=>outline[i][2]<=pdf.page);
  while(at!=null&&!rows.includes(at)){const level=outline[at][0];at=[...outline.keys()].slice(0,at).reverse().find(i=>outline[i][0]<level);}
  return at;
}
renderContents=function(){
  const outline=PDF_DOCS[pdf.doc].outline||[],panel=$('#pdf-contents-panel');
  if(panel.hidden)return;
  pdf.unfolded??=defaultUnfolded(outline);
  const current=shownCurrent(outline,shownRows(outline));
  const row=index=>{
    const [level,title,page]=outline[index],kids=childrenOf(outline,index).length,open=pdf.unfolded.has(index);
    const fold=kids?`<span class="pdf-toc-fold" data-pdf-fold="${index}" aria-hidden="true">${icon(open?'chevronDown':'chevronRightSmall')}</span>`:'<span class="pdf-toc-fold"></span>';
    return `<div class="pdf-toc-row level-${level} ${index===current?'current':''} ${index===pdf.tocFocus?'focused':''}" role="treeitem" aria-level="${level+1}" ${kids?`aria-expanded="${open}"`:''} data-pdf-jump="${page}" data-pdf-entry="${index}" tabindex="-1">${fold}<span class="pdf-toc-title">${title}</span><span class="pdf-toc-page">${page}</span></div>`;
  };
  panel.innerHTML=`<div class="pdf-panel-heading"><b>Contents</b><button class="icon-button" data-pdf="contents" aria-label="Close Contents">×</button></div><div class="pdf-toc-list" role="tree" aria-label="Contents">`+
    (outline.length?shownRows(outline).map(row).join(''):'<p class="pdf-panel-empty">This PDF has no contents.</p>')+'</div>';
};
function tocKey(event){
  const outline=PDF_DOCS[pdf.doc].outline||[],rows=shownRows(outline);
  let at=rows.indexOf(pdf.tocFocus??rows[0]);if(at<0)at=0;
  const index=rows[at],kids=childrenOf(outline,index),open=pdf.unfolded.has(index);
  const parent=()=>{for(let i=index-1;i>=0;i--)if(outline[i][0]<outline[index][0])return i;return index;};
  const moves={ArrowDown:()=>rows[Math.min(at+1,rows.length-1)],ArrowUp:()=>rows[Math.max(at-1,0)],Home:()=>rows[0],End:()=>rows[rows.length-1],
    ArrowRight:()=>{if(kids.length&&!open){pdf.unfolded.add(index);return index;}return kids[0]??index;},
    ArrowLeft:()=>{if(kids.length&&open){pdf.unfolded.delete(index);return index;}return parent();}};
  if(moves[event.key]){pdf.tocFocus=moves[event.key]();renderContents();return true;}
  if(event.key==='Enter'){pdf.picked={index,page:outline[index][2]};jumpTo(outline[index][2]);return true;}
  if(event.key==='Escape'){pdf.contents=false;pdf.tocFocus=null;renderPdf();return true;}
  return false;
}

/* A selection across pages: the end of page 5 and the start of page 6. */
function selectAcross(){
  const paragraphs=page=>[...$('#pdf-view').querySelectorAll(`.pdf-page[data-page="${page}"] .pdf-sheet p:not(.pdf-running)`)];
  const last=paragraphs(5).slice(-2),first=paragraphs(6).slice(0,1);
  [...last,...first].forEach(p=>p.innerHTML=`<span class="pdf-selected">${p.innerHTML}</span>`);
  const view=$('#pdf-view'),edge=view.querySelector('.pdf-page[data-page="6"]');
  view.scrollTop=edge.offsetTop-view.clientHeight/2;pdf.page=5;syncPdfPage();
  const box=first[0].getBoundingClientRect();
  openMenu(box.left+40,box.bottom+8,[{label:'Copy',action:'pdf-copy',key:'Ctrl+C'},{label:`Find “${last[0].textContent.slice(0,20).trimEnd()}…”`,action:'pdf-find-selection',key:'Ctrl+F'},'-',{label:'Copy page',action:'pdf-copy-page'}]);
}

/* pdfDefaults (pdf.js) has none of these: a new document starts with no way back, Contents folded
   as defaultUnfolded says (kept while the file is open), nothing focused in it, and a presentation at Fit. */
const additionsRenderPdf=renderPdf;
renderPdf=function(){additionsRenderPdf();renderBack();};
Object.assign(PDF_SCENES,{
  'pdf-back':()=>{showPdf('report',{page:2,scene:'pdf-back'});requestAnimationFrame(()=>requestAnimationFrame(()=>jumpTo(5)));},
  'pdf-contents-keys':()=>showPdf('report',{contents:true,page:7,tocFocus:10,unfolded:new Set([1,10]),scene:'pdf-contents-keys'}),
  'pdf-select-pages':()=>{showPdf('report',{page:5,scene:'pdf-select-pages'});requestAnimationFrame(()=>requestAnimationFrame(selectAcross));}
});
function initPdfAdditions(){
  $('#pdf-notice').insertAdjacentHTML('afterend','<div id="pdf-back" class="pdf-back" role="status" hidden></div>');
  const before=pdfAction;
  pdfAction=function(name,node){
    if(name==='back'){const page=pdf.back;pdf.back=null;scrollToPage(page);renderBack();}
    else if(name==='back-close'){pdf.back=null;renderBack();}
    else if(name==='contents'){
      // Contents opens with the branch in view unfolded, the reader's folds kept, and the keyboard on
      // the entry for the page in view.
      const outline=PDF_DOCS[pdf.doc].outline||[];
      if(!pdf.contents){
        pdf.unfolded=new Set([...(pdf.unfolded??[]),...defaultUnfolded(outline)]);
        pdf.tocFocus=shownCurrent(outline,shownRows(outline))??0;
      }else pdf.tocFocus=null;
      before(name,node);
    }
    else before(name,node);
  };
  document.addEventListener('click',event=>{
    const fold=event.target.closest('[data-pdf-fold]');
    if(fold){const index=+fold.dataset.pdfFold;pdf.unfolded.has(index)?pdf.unfolded.delete(index):pdf.unfolded.add(index);pdf.tocFocus=index;renderContents();return;}
    const entry=event.target.closest('[data-pdf-jump]');
    if(entry){pdf.tocFocus=null;if(entry.dataset.pdfEntry!=null)pdf.picked={index:+entry.dataset.pdfEntry,page:+entry.dataset.pdfJump};jumpTo(+entry.dataset.pdfJump);return;}
    // The report's own contents page links to its sections, as a PDF's links do.
    const link=event.target.closest('#pdf-view .pdf-toc li');
    if(link){jumpTo(+link.lastElementChild.textContent);return;}
    // A click in the pages takes the keyboard back from Contents.
    if(event.target.closest('#pdf-view')&&pdf.tocFocus!=null){pdf.tocFocus=null;renderContents();}
  });
  document.addEventListener('keydown',event=>{
    if(!pdfShown()||pdf.locked||pdf.present||$('#dialog').open)return;
    if(event.altKey&&event.key==='ArrowLeft'&&pdf.back!=null){event.preventDefault();event.stopImmediatePropagation();pdfAction('back');return;}
    if(pdf.contents&&pdf.tocFocus!=null&&tocKey(event)){event.preventDefault();event.stopImmediatePropagation();}
  },true);
}
initPdfAdditions();

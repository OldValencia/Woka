/* R110-004: chapters are start marks on the film's content, kept apart from the clips. A mark lives in
   a clip at a source time; where it lands on the result, and where its chapter ends, is worked out and
   never stored. A chapter runs until the next one starts. Marks a trim hides stay in the document. */
let chapterPickup=null;
const CHAPTER_FRAME=1/30;
Object.assign(icons,{chapters:'<path d="M6 4h12v16l-6-4.5L6 20z"/>'});
function chapterOf(id){return (state.chapters||[]).find(chapter=>chapter.id===id);}
function selectedChapter(){return chapterOf(state.selection);}
function docDuration(doc){return doc.clips.reduce((sum,clip)=>sum+clip.duration,0);}
/* Visible marks on the result, in order. A trimmed-away start lands on the clip's new edge; when several
   land there, the latest wins — the earlier chapters' content is gone. Nothing starts on the last frame. */
function chapterMarks(doc=state){
  const marks=[];let at=0;
  doc.clips.forEach(clip=>{
    const from=clip.sourceStart||0,speed=clip.speed||1,to=from+clip.duration*speed;
    const own=(doc.chapters||[]).filter(chapter=>chapter.clip===clip.id&&(clip.freeze||chapter.source<to)).sort((a,b)=>a.source-b.source);
    let last=null;
    own.forEach(chapter=>{
      const time=at+(clip.freeze?0:Math.max(0,chapter.source-from)/speed);
      if(last&&Math.abs(last.at-time)<1e-6)last.chapter=chapter;
      else{last={chapter,at:time};marks.push(last);}
    });
    at+=clip.duration;
  });
  const total=docDuration(doc);
  return marks.filter(mark=>mark.at<total-CHAPTER_FRAME/2);
}
/* What the viewer and the export read. Before the first mark is a stretch no chapter names yet. */
function chapterRanges(doc=state){
  const marks=chapterMarks(doc),total=docDuration(doc),ranges=[];
  if(marks.length&&marks[0].at>CHAPTER_FRAME/2)ranges.push({lead:true,start:0,end:marks[0].at});
  marks.forEach((mark,index)=>ranges.push({chapter:mark.chapter,start:mark.at,end:marks[index+1]?.at??total}));
  return ranges;
}
function chapterTitle(chapter){return chapter.name||'Untitled';}
function sourceAt(time){const {clip,start}=clipAt(time);return {clip:clip.id,source:clip.freeze?(clip.sourceStart||0):(clip.sourceStart||0)+(time-start)*(clip.speed||1)};}
function chapterFree(time,except){return time<duration()-CHAPTER_FRAME/2&&!chapterMarks().some(mark=>mark.chapter.id!==except&&Math.abs(mark.at-time)<CHAPTER_FRAME);}
function canAddChapter(){return chapterFree(state.time);}
function focusChapterTitle(){setTimeout(()=>{const input=$('#chapter-title');input?.focus();input?.select();},0);}
function addChapter(time=state.time){
  if(!chapterFree(time)){toast(time>=duration()-CHAPTER_FRAME?'A chapter cannot start on the last frame.':'A chapter already starts here.');return;}
  commit(()=>{const id=uid('chapter');state.chapters=[...(state.chapters||[]),{id,...sourceAt(time),name:''}];state.selection=id;state.tool='clip';});
  focusChapterTitle();
}
function deleteChapter(id=state.selection){
  if(!chapterOf(id))return;
  commit(()=>{state.chapters=state.chapters.filter(chapter=>chapter.id!==id);if(state.selection===id)state.selection=null;});
  toast('Chapter removed. The one before it now runs on.',true);
}
/* Merging keeps the earlier chapter: its start stays, the later start goes. */
function mergeChapter(id,withNext){
  const marks=chapterMarks(),index=marks.findIndex(mark=>mark.chapter.id===id);
  const gone=withNext?marks[index+1]:marks[index];
  if(index<0||!gone||(!withNext&&index===0))return;
  commit(()=>{state.chapters=state.chapters.filter(chapter=>chapter.id!==gone.chapter.id);state.selection=withNext?id:marks[index-1].chapter.id;});
}
function saveChapterTitle(input){
  const chapter=chapterOf(input.dataset.chapter);if(!chapter)return;
  const name=input.value.trim();input.value=input.defaultValue=name;
  if(name===(chapter.name??''))return;
  commit(()=>{chapter.name=name;},()=>{renderTimeline();renderEditStatus();});
}
/* "Starts at": h:mm:ss.f, m:ss.f or seconds; past a neighbour as Move start… goes. False, with the reason, where none can start. */
function parseChapterTime(text){
  const parts=text.trim().split(':');
  if(parts.length>3||!/^\d+(\.\d*)?$/.test(parts.at(-1))||parts.slice(0,-1).some(part=>!/^\d+$/.test(part)))return null;
  const seconds=Number(parts.at(-1)),units=parts.slice(0,-1).map(Number);
  if((units.length&&seconds>=60)||(units.length===2&&units[1]>=60))return null;
  return units.reduce((total,unit)=>total*60+unit,0)*60+seconds;
}
function saveChapterStart(input){
  const chapter=chapterOf(input.dataset.chapter);if(!chapter)return false;
  const range=chapterRanges().find(each=>each.chapter?.id===chapter.id);
  if(!range||input.value.trim()===formatTime(range.start))return true;
  const time=parseChapterTime(input.value);
  const why=time===null?'Type a time like 1:05.5, or seconds.':time>=duration()?`The video ends at ${formatTime(duration())}.`:!chapterFree(time,chapter.id)?(time>=duration()-CHAPTER_FRAME?'A chapter cannot start on the last frame.':'A chapter already starts here.'):null;
  if(why){toast(why);input.value=input.defaultValue;return false;}
  commit(()=>Object.assign(chapter,sourceAt(time)));
  return true;
}
/* Clip edits carry their marks: a split hands the later ones on, a join takes them back, a copy copies them. */
function chaptersSplit(clip,right){(state.chapters||[]).forEach(chapter=>{if(chapter.clip===clip.id&&chapter.source>=right.sourceStart)chapter.clip=right.id;});}
function chaptersJoin(from,into){(state.chapters||[]).forEach(chapter=>{if(chapter.clip===from.id)chapter.clip=into.id;});}
function chaptersDuplicate(clip,copy){state.chapters=[...(state.chapters||[]),...(state.chapters||[]).filter(chapter=>chapter.clip===clip.id).map(chapter=>({...chapter,id:uid('chapter'),clip:copy.id}))];}
function chaptersDelete(id){state.chapters=(state.chapters||[]).filter(chapter=>chapter.clip!==id);}
/* Undo all cuts lays every mark back on the one full clip; copies of a mark collapse into one. */
function chaptersOnto(clip){const seen=new Set();state.chapters=(state.chapters||[]).filter(chapter=>{const key=chapter.source.toFixed(3);if(seen.has(key))return false;seen.add(key);chapter.clip=clip.id;return true;});}
function chapterRowHtml(pos,span){
  const ranges=chapterRanges(),total=duration();
  const ghost=(start,end)=>`<button class="chapter-ghost" data-action="chapter-lead" style="left:${pos(start)}%;width:calc(${(end-start)/span*100}% - 2px)" data-tip="Start a chapter at the beginning of the video">${icon('plus')}<span>Add chapter</span></button>`;
  const cells=ranges.length?ranges.map(range=>range.lead?ghost(range.start,range.end):`<button class="chapter ${state.selection===range.chapter.id?'selected':''} ${range.chapter.name?'':'untitled'}" data-chapter="${range.chapter.id}" style="left:${pos(range.start)}%;width:calc(${(range.end-range.start)/span*100}% - 2px)" aria-label="${escapeHtml(chapterTitle(range.chapter))}, ${formatTime(range.start)} to ${formatTime(range.end)}"><span class="chapter-start" data-chapter-start data-tip="Drag to move where this chapter starts"></span><span class="chapter-name">${escapeHtml(chapterTitle(range.chapter))}</span></button>`).join(''):ghost(0,total);
  return `<div class="track-line chapter-row">${trackLabel('chapters','Chapters')}<div class="lane chapter-lane">${cells}</div></div>`;
}
/* Dragged, a start stops a frame short of its neighbours; "Move start…" in its menu lifts that limit. */
function dragChapterStart(event,id){
  event.preventDefault();
  const before=JSON.stringify(state),chapter=chapterOf(id),marks=chapterMarks(),index=marks.findIndex(mark=>mark.chapter.id===id),total=duration();
  const lo=index>0?marks[index-1].at+CHAPTER_FRAME:0,hi=(marks[index+1]?.at??total)-CHAPTER_FRAME;
  state.selection=id;hideSkim();timelineDragging=true;let moved=false;
  const move=e=>{
    moved=true;
    const hit=snapTime(clamp(timeAtX(e.clientX),lo,hi),e.altKey),time=clamp(hit.value,lo,hi);
    Object.assign(chapter,sourceAt(time));
    renderTimeline();showGuide(hit.guide===time?time:null);showBadge(e,formatTime(time));renderInspector();
  };
  const up=()=>{document.removeEventListener('pointermove',move);timelineDragging=false;hideBadge();showGuide(null);if(moved){remember(before);state.dirty=true;}render();};
  document.addEventListener('pointermove',move);document.addEventListener('pointerup',up,{once:true});
}
function pickUpChapter(id){
  const chapter=chapterOf(id);if(!chapter)return;
  chapterPickup={id,before:JSON.stringify(state),origin:{clip:chapter.clip,source:chapter.source}};
  state.selection=id;render();
  $('#timeline').classList.add('chapter-pickup');
  toast('Move the pointer to where the chapter should start, then click. Esc cancels.');
}
function movePickup(event){
  if(!chapterPickup||!$('#ruler'))return;
  const chapter=chapterOf(chapterPickup.id),hit=snapTime(Math.min(timeAtX(event.clientX),duration()-CHAPTER_FRAME),event.altKey);
  const free=chapterFree(hit.value,chapterPickup.id);
  if(free)Object.assign(chapter,sourceAt(hit.value));
  renderTimeline();showGuide(free?hit.guide:null);showBadge(event,free?formatTime(hit.value):'Another chapter starts here');
}
function endPickup(place){
  if(!chapterPickup)return false;
  const {before,origin,id}=chapterPickup;chapterPickup=null;
  $('#timeline').classList.remove('chapter-pickup');hideBadge();showGuide(null);hideToast();
  if(place){remember(before);state.dirty=true;}else Object.assign(chapterOf(id),origin);
  render();return true;
}
function chapterMenu(){
  const chapter=selectedChapter(),marks=chapterMarks(),index=marks.findIndex(mark=>mark.chapter.id===chapter.id);
  return [{label:'Rename',action:'rename-chapter'},{label:'Move start…',action:'pickup-chapter'},'-',{label:'Merge with previous',action:'merge-chapter-previous',disabled:index<=0},{label:'Merge with next',action:'merge-chapter-next',disabled:index<0||index>=marks.length-1},'-',{label:'Delete chapter',action:'delete-chapter',key:'Del',danger:true}];
}
function chapterScopeHtml(chapter){
  const range=chapterRanges().find(each=>each.chapter?.id===chapter.id);
  return `<div class="scope clip-scope">
      ${button('scope-all',`${icon('chevronLeft')} Whole video`,'crumb clip-scope-back','data-tip="Back to settings for the whole video (Esc)"')}
      <div class="chapter-title">
        <label class="chapter-title-name" for="chapter-title">
          <span class="chapter-title-heading"><span id="chapter-title-label">Chapter title</span><span class="chapter-duration">${range?`${formatTime(range.start)} – ${formatTime(range.end)}`:''}</span></span>
          <span class="chapter-title-entry">
            <input id="chapter-title" class="text-input" data-chapter="${chapter.id}" value="${escapeHtml(chapter.name??'')}" placeholder="Untitled" aria-labelledby="chapter-title-label">
            ${icon('markup')}
          </span>
        </label>
        <label class="chapter-start-row" for="chapter-start"><span>Starts at</span><input id="chapter-start" class="chapter-start-input" data-chapter="${chapter.id}" value="${range?formatTime(range.start):''}" spellcheck="false"></label>
      </div>
    </div>`;
}
/* The Clips tab with nothing selected: every clip and every chapter, each row selecting what it names. */
function clipsOverview(){
  const row=(action,id,label,meta,cls='')=>`<button class="overview-row ${cls}" data-action="${action}" ${id?`data-id="${id}"`:''}><span>${label}</span><time>${meta}</time></button>`;
  const clips=state.clips.map(clip=>row('select-clip',clip.id,clipLabel(clip),`${clip.duration.toFixed(1)} s${clip.freeze?' · still':clip.speed!==1?` · ${clip.speed}×`:''}`)).join('');
  const ranges=chapterRanges();
  const chapters=ranges.map(range=>range.lead?row('chapter-lead',null,`${icon('plus')} Add chapter`,formatTime(range.start),'ghost'):row('select-chapter',range.chapter.id,escapeHtml(chapterTitle(range.chapter)),formatTime(range.start),range.chapter.name?'':'untitled')).join('');
  return `${section('Clips',`<div class="overview-list">${clips}</div>${wellButton('split','clips','Split at playhead','','data-tip="Split the clip under the playhead (S)"')}`)}${section('Chapters',`${ranges.length?`<div class="overview-list">${chapters}</div>`:'<p class="chapter-note">No chapters yet. Add one where a part of the video begins.</p>'}${wellButton('add-chapter','plus','Add chapter at playhead')}`)}`;
}
/* "Save chapter" saves nothing the edit has not already taken: it leaves the chapter as "Whole video" does,
   a close the hand looks for under the fields (the author, 2026-12-05). Enter in either field does the same. */
function chapterPanel(){return `<p class="chapter-note">A chapter runs until the next one starts. Drag its start on the timeline, or use Move start… to place it past a neighbour.</p>${wellButton('save-chapter','check','Save chapter')}${textAction('delete-chapter','trash','Delete chapter')}`;}
function leaveChapter(){state.selection=null;render();}
function initChapters(){
  document.addEventListener('pointermove',movePickup);
  document.addEventListener('pointerdown',event=>{if(!chapterPickup)return;event.preventDefault();event.stopPropagation();endPickup(event.button===0&&!!event.target.closest('#timeline'));},true);
  document.addEventListener('keydown',event=>{if(event.key==='Escape'&&chapterPickup){event.preventDefault();event.stopImmediatePropagation();endPickup(false);}},true);
}

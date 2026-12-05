/* The folder's file operations (R110-008): Delete asks first, and a copy shows its progress
   as a percent with a Cancel. Copy… and Move… open a folder picker in the app, which the prototype does not
   draw; their pill is Duplicate's with another verb. */
let copyAnimation=null;
function subjectOf(ids){const items=ids.map(id=>libraryMedia.find(each=>each.id===id));return items.length===1?`“${items[0].name}”`:`${items.length} items`;}
function trashDialog(ids){
  modal('Move to Trash?',`<p>${escapeHtml(subjectOf(ids))} will be moved to the Trash. You can restore ${ids.length===1?'it':'them'} from there.</p>${button('files-trash','Move to Trash','secondary wide danger')}${button('close-modal','Cancel','quiet wide')}`);
}
function copyJob(verb,ids){
  clearTimeout(toastTimer);copyAnimation?.cancel();
  const node=$('#toast'),subject=subjectOf(ids);
  node.innerHTML=`<span>${escapeHtml(verb.running)} ${escapeHtml(subject)} — <span class="files-percent">0</span> %</span><button data-action="files-cancel">Cancel</button>`;
  node.classList.add('visible');
  // Text and a percent, no bar: the app's pill is `FrameExportBanner`'s, with a Cancel.
  copyAnimation=node.animate([{},{}],{duration:6000});
  const shown=node.querySelector('.files-percent'),tick=setInterval(()=>{if(!copyAnimation){clearInterval(tick);return;}shown.textContent=Math.round((copyAnimation.currentTime??0)/60);},100);
  copyAnimation.finished.then(()=>{copyAnimation=null;toast(`${verb.done} ${subject}`);}).catch(()=>{});
  lib.copyVerb=verb;
}
const DUPLICATE={running:'Duplicating',done:'Duplicated',noun:'Duplicate'};
function initLibraryFiles(){
  document.addEventListener('click',event=>{
    const action=event.target.closest('[data-action^="files-"]')?.dataset.action;if(!action)return;
    if(action==='files-trash'){$('#dialog').close();endSelecting();}
    if(action==='files-cancel'){copyAnimation?.cancel();copyAnimation=null;toast(`${lib.copyVerb.noun} cancelled`);}
  });
}
initLibraryFiles();

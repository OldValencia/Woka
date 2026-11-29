# ME-236 — Hardware decoding for editor playback lanes

| | |
|---|---|
| **State** | Specified, editor benchmark before enabling |
| **Depends on** | [ME-232 lane pool and handoff](../../video-editor/playback/tickets/ME-232-joins-without-a-stall.md), [EK-002 CUDA playback](../../../implemented/eight-k-playback/tickets/EK-002-viewer-integration.md) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Reduce how long an editor playback lane takes to prepare video after a long-GOP seek while another lane is playing. Keep frame timing, HDR and Dolby Vision behavior consistent with the software path.

**Baseline.** In the [November 10 probe](../../video-editor/playback/playback.md#measured--me-236-2026-11-10), native HEVC with CUDA on the RTX 5080 reduced the worst seek plus three frames from 3,467 to 460 ms at 4K. Four CUDA decoders used approximately 2.8 GB of additional device memory and similar host RAM. The native CUDA samples kept frame side data, whereas `hevc_cuvid` lost it. D3D11VA on the integrated AMD produced inconsistent gains. Measure again through the running editor and its lane handoff.

## Steps

1. Add a benchmark through the editor's lane pool. Use the probe's 4K Main10 fixture and a sequence of short, reordered clips spanning long seeks. Capture next-lane readiness and visible stalls or dropped frames at joins. Compare software and CUDA with the same scale, selected stream and timeline. Record peak and settled host memory, device-memory estimates at each pool size, and memory after returning from the editor.
2. Evaluate reuse of `AcceleratedFrameGrabber`, `CudaVideoCodec` and `CudaVideoDecoder` from EK-002 for `openLaneGrabber`. Start with the measured Windows NVIDIA HEVC Main10 path. Define lane-specific eligibility and a device-memory budget from the editor measurements. Cover both the active decoder and prepared lanes in the budget, including grabbers traded at a join. Keep a software route for unsupported streams, filters, devices and exhausted budgets. Preserve the existing viewer acceleration policy.
3. Verify decoded timestamps, pixels and the HDR/Dolby Vision metadata the editor consumes, through lane preparation, cloning and handoff. Check both native and scaled output and the final editor image. Preserve the separate audio path and existing A/V sync behavior. On an open, seek, transfer or decode failure, release acceleration resources and resume with software at the requested media position. Treat cancellation as cancellation. Verify cleanup on repeated seek, stream or scale changes, leaving the editor, and cancellation during preparation.
4. Record the enablement decision against measured join latency, metadata and memory. Enable the measured configurations that meet the editor's playback and resource budget. Keep other configurations on software.

## Done when

- The running editor shows a measured reduction in pre-roll on the target hardware, with join timings and memory numbers attached to the ticket. The software path still plays the same edited timeline on an unsupported or unavailable device.
- HDR/Dolby Vision frames preserve expected metadata and presentation across joins. Existing lane and audio-sync regressions pass, including reordered clips, speed and freezes.
- Forced acceleration failure resumes at the correct result position, and a repeated open, seek and close cycle releases the pool's native resources.

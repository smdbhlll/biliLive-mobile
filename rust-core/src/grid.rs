use serde::{Deserialize, Serialize};

pub const MONITOR_GRID_COLUMNS: usize = 3;
pub const MONITOR_GRID_ROWS: usize = 3;
pub const MONITOR_MAX_ROOMS: usize = 9;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MonitorRoomTileInput {
    pub id: String,
    pub size: String,
    pub muted: bool,
    pub volume: f32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MonitorRoomPlacement {
    pub id: String,
    pub size: String,
    pub col: usize,
    pub row: usize,
    pub col_span: usize,
    pub row_span: usize,
    pub muted: bool,
    pub volume: f32,
    pub available_sizes: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct MonitorGridResult {
    pub valid: bool,
    pub placements: Vec<MonitorRoomPlacement>,
    pub used_cells: usize,
    pub free_cells: usize,
}

pub fn parse_tile_size(size: &str) -> (usize, usize) {
    let mut parts = size.split('x');
    let w = parts
        .next()
        .and_then(|s| s.parse::<usize>().ok())
        .unwrap_or(1)
        .clamp(1, MONITOR_GRID_COLUMNS);
    let h = parts
        .next()
        .and_then(|s| s.parse::<usize>().ok())
        .unwrap_or(1)
        .clamp(1, MONITOR_GRID_ROWS);
    (w, h)
}

fn try_pack(tiles: &[(usize, usize)]) -> Option<Vec<(usize, usize)>> {
    let mut occupied = [[false; MONITOR_GRID_COLUMNS]; MONITOR_GRID_ROWS];
    let mut positions = Vec::with_capacity(tiles.len());

    for &(w, h) in tiles {
        let mut placed = None;
        'outer: for r in 0..=MONITOR_GRID_ROWS.saturating_sub(h) {
            for c in 0..=MONITOR_GRID_COLUMNS.saturating_sub(w) {
                let mut fits = true;
                for dr in 0..h {
                    for dc in 0..w {
                        if occupied[r + dr][c + dc] {
                            fits = false;
                            break;
                        }
                    }
                    if !fits {
                        break;
                    }
                }
                if fits {
                    for dr in 0..h {
                        for dc in 0..w {
                            occupied[r + dr][c + dc] = true;
                        }
                    }
                    placed = Some((c, r));
                    break 'outer;
                }
            }
        }
        positions.push(placed?);
    }

    Some(positions)
}

/// Packs up to 9 monitor room tiles into a 3x3 grid and computes valid resize options per tile.
pub fn pack_monitor_grid(rooms: &[MonitorRoomTileInput]) -> MonitorGridResult {
    let capped: Vec<MonitorRoomTileInput> = rooms.iter().take(MONITOR_MAX_ROOMS).cloned().collect();
    let dims: Vec<(usize, usize)> = capped.iter().map(|r| parse_tile_size(&r.size)).collect();

    let (valid, positions) = match try_pack(&dims) {
        Some(pos) => (true, pos),
        None => {
            // Fallback to 1x1 packing when requested spans overflow 3x3
            let fallback_dims = vec![(1usize, 1usize); capped.len()];
            (false, try_pack(&fallback_dims).unwrap_or_default())
        }
    };

    let all_sizes = ["1x1", "2x1", "1x2", "2x2", "3x1", "1x3", "3x2", "2x3", "3x3"];
    let mut placements = Vec::with_capacity(capped.len());
    let mut used_cells = 0usize;

    for (idx, room) in capped.iter().enumerate() {
        let (col, row) = positions.get(idx).copied().unwrap_or((0, 0));
        let (w, h) = if valid { dims[idx] } else { (1, 1) };
        used_cells += w * h;

        let mut available_sizes = Vec::new();
        for candidate in all_sizes {
            let mut test_dims = dims.clone();
            test_dims[idx] = parse_tile_size(candidate);
            if try_pack(&test_dims).is_some() {
                available_sizes.push(candidate.to_string());
            }
        }

        placements.push(MonitorRoomPlacement {
            id: room.id.clone(),
            size: format!("{}x{}", w, h),
            col,
            row,
            col_span: w,
            row_span: h,
            muted: room.muted,
            volume: room.volume.clamp(0.0, 1.0),
            available_sizes,
        });
    }

    let total_cells = MONITOR_GRID_COLUMNS * MONITOR_GRID_ROWS;
    MonitorGridResult {
        valid,
        placements,
        used_cells,
        free_cells: total_cells.saturating_sub(used_cells),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_pack_grid_with_large_tile() {
        let rooms = vec![
            MonitorRoomTileInput {
                id: "r1".into(),
                size: "2x2".into(),
                muted: false,
                volume: 1.0,
            },
            MonitorRoomTileInput {
                id: "r2".into(),
                size: "1x1".into(),
                muted: true,
                volume: 0.5,
            },
            MonitorRoomTileInput {
                id: "r3".into(),
                size: "1x1".into(),
                muted: true,
                volume: 0.5,
            },
        ];
        let packed = pack_monitor_grid(&rooms);
        assert!(packed.valid);
        assert_eq!(packed.used_cells, 6);
        assert_eq!(packed.free_cells, 3);
        assert_eq!(packed.placements[0].col, 0);
        assert_eq!(packed.placements[0].row, 0);
        assert_eq!(packed.placements[1].col, 2);
        assert_eq!(packed.placements[1].row, 0);
        assert_eq!(packed.placements[2].col, 2);
        assert_eq!(packed.placements[2].row, 1);
    }
}

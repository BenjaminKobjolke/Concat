// SPDX-License-Identifier: AGPL-3.0-or-later
// SPDX-FileCopyrightText: 2026 Jareer Abdullah

//! Sliding a clip's source window without changing its place or length.

use crate::model::ItemId;
use crate::time::TickDur;

use super::speed::{map_of, window_limits};
use super::{CommandError, Ed};

impl Ed<'_> {
    /// `slipClip`.
    pub(crate) fn slip(&mut self, id: ItemId, delta: TickDur) -> Result<(), CommandError> {
        let Some(item) = self.d.items.get(id).cloned() else {
            return Ok(());
        };
        if map_of(&item).is_none() {
            return Ok(());
        }

        let (low, high) = window_limits(self.d, &item);
        let mut shift = delta;
        if let Some(low) = low {
            shift = shift.max(low - item.offset);
        }
        if let Some(high) = high {
            shift = shift.min(high - (item.offset + item.len));
        }
        if shift == TickDur::ZERO {
            return Ok(());
        }
        self.update(id, |item| item.offset += shift)
    }
}

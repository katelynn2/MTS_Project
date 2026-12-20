import { BadRequestException, Injectable } from '@nestjs/common';
import type { Prisma } from '../generated/prisma/client.js';

type Tx = Prisma.TransactionClient;

export const LedgerType = {
  SIGNUP_BONUS: 'SIGNUP_BONUS',
  HOLD: 'HOLD',
  RELEASE: 'RELEASE',
  PAYMENT: 'PAYMENT',
  EARNING: 'EARNING',
  REDEMPTION: 'REDEMPTION',
} as const;

/**
 * All wallet mutations go through here, inside the caller's transaction,
 * so each balance change has a matching points_ledger row.
 * Ledger amount sign: + adds to available points, - removes from them.
 */
@Injectable()
export class PointsService {
  async credit(
    tx: Tx,
    userId: number,
    amount: number,
    entryType: string,
    description: string,
    transactionId?: number,
  ) {
    await tx.wallets.update({
      where: { user_id: userId },
      data: { available_points: { increment: amount } },
    });
    await this.log(tx, userId, amount, entryType, description, transactionId);
  }

  /** Removes available points; fails if the balance is too low. */
  async debit(
    tx: Tx,
    userId: number,
    amount: number,
    entryType: string,
    description: string,
    transactionId?: number,
  ) {
    const res = await tx.wallets.updateMany({
      where: { user_id: userId, available_points: { gte: amount } },
      data: { available_points: { decrement: amount } },
    });
    if (res.count === 0) throw new BadRequestException('Not enough points');
    await this.log(tx, userId, -amount, entryType, description, transactionId);
  }

  /** Moves points from available to held (reserved for a pending borrow). */
  async hold(tx: Tx, userId: number, amount: number, transactionId: number) {
    const res = await tx.wallets.updateMany({
      where: { user_id: userId, available_points: { gte: amount } },
      data: {
        available_points: { decrement: amount },
        held_points: { increment: amount },
      },
    });
    if (res.count === 0) throw new BadRequestException('Not enough points');
    await this.log(
      tx,
      userId,
      -amount,
      LedgerType.HOLD,
      `Points held for borrow #${transactionId}`,
      transactionId,
    );
  }

  /** Returns held points to available (borrow rejected or cancelled). */
  async release(tx: Tx, userId: number, amount: number, transactionId: number) {
    await tx.wallets.update({
      where: { user_id: userId },
      data: {
        available_points: { increment: amount },
        held_points: { decrement: amount },
      },
    });
    await this.log(
      tx,
      userId,
      amount,
      LedgerType.RELEASE,
      `Points released for borrow #${transactionId}`,
      transactionId,
    );
  }

  /** Pays held points from borrower to owner (borrow completed). */
  async settle(
    tx: Tx,
    borrowerId: number,
    ownerId: number,
    amount: number,
    transactionId: number,
  ) {
    await tx.wallets.update({
      where: { user_id: borrowerId },
      data: { held_points: { decrement: amount } },
    });
    await this.log(
      tx,
      borrowerId,
      0,
      LedgerType.PAYMENT,
      `Paid ${amount} held points for borrow #${transactionId}`,
      transactionId,
    );
    await this.credit(
      tx,
      ownerId,
      amount,
      LedgerType.EARNING,
      `Earned from lending, borrow #${transactionId}`,
      transactionId,
    );
  }

  private log(
    tx: Tx,
    userId: number,
    amount: number,
    entryType: string,
    description: string,
    transactionId?: number,
  ) {
    return tx.points_ledger.create({
      data: {
        user_id: userId,
        amount,
        entry_type: entryType,
        description,
        transaction_id: transactionId ?? null,
      },
    });
  }
}

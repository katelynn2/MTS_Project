
import { BadRequestException, Injectable } from '@nestjs/common';
import type { Prisma } from '../generated/prisma/client.js';
import { ACTIVE_BORROW_STATUSES } from '../borrowings/borrowings.dto.js';

type Tx = Prisma.TransactionClient;

export const LedgerType = {
  SIGNUP_BONUS: 'SIGNUP_BONUS',
  HOLD: 'HOLD',
  RELEASE: 'RELEASE',
  PAYMENT: 'PAYMENT',
  EARNING: 'EARNING',
  REDEMPTION: 'REDEMPTION',
} as const;

@Injectable()
export class PointsService {

  /**
   * Add points to a user's wallet.
   */
  async credit(
    tx: Tx,
    userId: number,
    amount: number,
    entryType: string,
    description: string,
    transactionId?: number,
  ) {
    if (amount < 0) {
      throw new BadRequestException('Invalid points amount');
    }

    if (amount === 0) return;

    await tx.wallets.update({
      where: { user_id: userId },
      data: {
        available_points: { increment: amount },
      },
    });

    await this.log(
      tx,
      userId,
      amount,
      entryType,
      description,
      transactionId,
    );
  }

  private async getCommittedPoints(
    tx: Tx,
    userId: number,
  ): Promise<number> {
    const transactions =
      await tx.borrowing_transactions.findMany({
        where: {
          borrower_id: userId,
          status: {
            in: [...ACTIVE_BORROW_STATUSES],
          },
        },
        select: {
          points: true,
        },
      });

    return transactions.reduce(
      (total, transaction) => total + transaction.points,
      0,
    );
  }

  async hold(
    tx: Tx,
    userId: number,
    amount: number,
    transactionId: number,
  ) {
    if (amount < 0) {
      throw new BadRequestException('Invalid points amount');
    }

    if (amount === 0) return;

    const wallet = await tx.wallets.findUnique({
      where: { user_id: userId },
      select: {
        available_points: true,
      },
    });

    if (!wallet) {
      throw new BadRequestException('Wallet not found');
    }

    const committed = await this.getCommittedPoints(
      tx,
      userId,
    );

    if (wallet.available_points < committed) {
      throw new BadRequestException(
        `Not enough points for borrowing #${transactionId}`,
      );
    }

  }

  async release(
    tx: Tx,
    userId: number,
    amount: number,
    transactionId: number,
  ) {
    void tx;
    void userId;
    void amount;
    void transactionId;
  }

  async debit(
    tx: Tx,
    userId: number,
    amount: number,
    entryType: string,
    description: string,
    transactionId?: number,
  ) {
    if (amount < 0) {
      throw new BadRequestException('Invalid points amount');
    }

    if (amount === 0) return;

    const committed = await this.getCommittedPoints(
      tx,
      userId,
    );

    const requiredBalance = amount + committed;

    const result = await tx.wallets.updateMany({
      where: {
        user_id: userId,
        available_points: {
          gte: requiredBalance,
        },
      },
      data: {
        available_points: {
          decrement: amount,
        },
      },
    });

    if (result.count === 0) {
      throw new BadRequestException(
        'Not enough available points',
      );
    }

    await this.log(
      tx,
      userId,
      -amount,
      entryType,
      description,
      transactionId,
    );
  }

  async settle(
    tx: Tx,
    borrowerId: number,
    ownerId: number,
    amount: number,
    transactionId: number,
  ) {
    if (amount <= 0) return;

    await this.debit(
      tx,
      borrowerId,
      amount,
      LedgerType.PAYMENT,
      `Paid ${amount} points for borrow #${transactionId}`,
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
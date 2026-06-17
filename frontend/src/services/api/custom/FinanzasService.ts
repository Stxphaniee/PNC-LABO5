import Service from '@/services/core/Service'
import type Cuenta from '@/models/api/entities/Cuenta'
import type Movimiento from '@/models/api/entities/Movimiento'
import type Categoria from '@/models/api/entities/Categoria'
import { appSettings } from '@/AppSettings'
import PaginationResponse from '@/models/api/core/PaginationResponse'

export default class FinanzasService extends Service<Cuenta> {
  constructor() {
    super({
      origin: appSettings.apiService,
      endpoint: '/finanzas',
    })
  }

  public async getCuentas(): Promise<Cuenta[]> {
    const res = await this.axios.get<Cuenta[]>('/finanzas/cuentas')
    return res.data
  }

  public async crearCuenta(payload: {
    alias: string
    moneda: string
    saldoBase: number
    tipo: string
  }): Promise<Cuenta> {
    const res = await this.axios.post<Cuenta>('/finanzas/cuentas', payload)
    return res.data
  }

  public async getMovimientos(params?: {
    page?: number
    size?: number
    start?: string
    end?: string
  }): Promise<PaginationResponse<Movimiento>> {
    const res = await this.axios.get<PaginationResponse<Movimiento>>(
      '/finanzas/movimientos',
      { params }
    )
    return res.data
  }

  public async realizarTransferencia(payload: {
    cuentaOrigenId: number
    cuentaDestinoId: number
    monto: number
    descripcion?: string
  }): Promise<{ message: string }> {
    const res = await this.axios.post<{ message: string }>(
      '/finanzas/transferencias',
      payload
    )
    return res.data
  }

  public async getCategorias(): Promise<Categoria[]> {
    const res = await this.axios.get<Categoria[]>('/finanzas/categorias')
    return res.data
  }
}

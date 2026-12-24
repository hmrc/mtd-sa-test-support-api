/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package v1.createAmendCodingOutUnderpayments

import api.config.AppConfig
import api.connectors.DownstreamUri.StubUri
import api.connectors.httpparsers.StandardDownstreamHttpParser.*
import api.connectors.{BaseDownstreamConnector, DownstreamOutcome, DownstreamUri}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.http.client.HttpClientV2
import v1.createAmendCodingOutUnderpayments.model.request.CreateAmendCodingOutUnderpaymentsRequestData
import v1.createAmendCodingOutUnderpayments.model.response.CreateAmendCodingOutUnderpaymentsResponse

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class CreateAmendCodingOutUnderpaymentsConnector @Inject() (val http: HttpClientV2, val appConfig: AppConfig) extends BaseDownstreamConnector {

  def createAmendCodingOutUnderpayments(request: CreateAmendCodingOutUnderpaymentsRequestData)(implicit
      hc: HeaderCarrier,
      ec: ExecutionContext,
      correlationId: String): Future[DownstreamOutcome[CreateAmendCodingOutUnderpaymentsResponse]] = {

    import request.*

    val downstreamUri: DownstreamUri[CreateAmendCodingOutUnderpaymentsResponse] = StubUri[CreateAmendCodingOutUnderpaymentsResponse](
      s"test-support/accounts/self-assessment/collection/tax-code/$nino/${taxYear.asTysDownstream}"
    )

    put(body, downstreamUri)
  }

}
